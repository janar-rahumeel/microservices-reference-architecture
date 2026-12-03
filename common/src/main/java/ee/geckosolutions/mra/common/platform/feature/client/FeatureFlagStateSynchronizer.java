/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ee.geckosolutions.mra.common.platform.feature.client;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagRegistrationV1Request;
import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagStateV1Response;
import ee.geckosolutions.mra.common.platform.feature.FeatureProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;
import org.togglz.core.Feature;
import org.togglz.core.metadata.FeatureMetaData;
import org.togglz.core.repository.FeatureState;
import org.togglz.core.spi.FeatureProvider;

@Slf4j
@RequiredArgsConstructor
public class FeatureFlagStateSynchronizer implements SmartLifecycle {

    private static final double POLL_JITTER = 0.1;

    private final FeatureServerClient featureServerClient;
    private final RemoteStateRepository stateRepository;
    private final FeatureProvider featureProvider;
    private final String owner;
    private final FeatureProperties.Client.Synchronizer synchronizer;
    private final ThreadPoolTaskScheduler taskScheduler;
    private final BackOff retryBackOff;
    private final Set<Feature> pendingRegistrations = ConcurrentHashMap.newKeySet();

    private @Nullable BackOffExecution retryBackOffExecution;
    private @Nullable String eTag;
    private volatile @Nullable Instant loadedAt;
    private volatile boolean running;

    @Override
    public void start() {
        featureProvider.getFeatures().forEach(this::registerAtStartup);
        refresh();
        taskScheduler.initialize();
        taskScheduler.schedule(this::runCycle, ignored -> taskScheduler.getClock().instant().plus(nextDelay()));
        running = true;
    }

    @Override
    public void stop() {
        running = false;
        taskScheduler.shutdown();
    }

    @Override
    public boolean isAutoStartup() {
        return synchronizer.isAutoStartup();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        // start before the web server accepts requests
        return 0;
    }

    private synchronized void refresh() {
        try {
            featureServerClient.retrieveStatesIfChanged(owner, eTag).ifPresent(states -> {
                apply(states.states());
                eTag = states.eTag();
            });
            loadedAt = taskScheduler.getClock().instant();
        } catch (FeatureServerUnavailableException e) {

            if (loadedAt == null) {
                log.warn(
                        "Feature flag states are unavailable, flags evaluate to their stored states or defaults: {}",
                        e.getMessage());
            } else {
                log.warn(
                        "Feature flag states could not be refreshed, keeping states loaded at {}: {}",
                        loadedAt,
                        e.getMessage());
            }
        }
    }

    private void apply(List<FeatureFlagStateV1Response> states) {
        Map<String, Feature> features = features();
        int changedStates = 0;

        for (FeatureFlagStateV1Response state : states) {
            Feature feature = features.get(state.getName());

            if (feature == null) {
                log.debug("Ignoring state of unknown feature flag: {}", state.getName());
                continue;
            }

            FeatureState featureState = new FeatureState(feature, state.isEnabled()).setStrategyId(state.getStrategyId());
            state.getParameters().forEach(featureState::setParameter);

            if (stateRepository.update(featureState)) {
                changedStates++;
                log.info(
                        "Feature flag {} changed: enabled={}, strategy={}, parameters={}",
                        state.getName(),
                        state.isEnabled(),
                        state.getStrategyId(),
                        state.getParameters());
            }
        }

        log.debug("Applied {} feature flag states, {} changed", states.size(), changedStates);
    }

    private Map<String, Feature> features() {
        Map<String, Feature> features = new LinkedHashMap<>();
        featureProvider.getFeatures().forEach(feature -> features.put(feature.name(), feature));
        return features;
    }

    private void registerAtStartup(Feature feature) {
        try {
            register(feature);
        } catch (FeatureServerUnavailableException e) {
            log.warn("Feature flag {} could not be registered, retrying in the background: {}", feature.name(), e.getMessage());
            pendingRegistrations.add(feature);
        }
    }

    private void retryPendingRegistrations() {
        for (Feature feature : pendingRegistrations) {
            try {
                register(feature);
                pendingRegistrations.remove(feature);
            } catch (FeatureServerUnavailableException e) {
                log.debug("Feature flag {} could still not be registered: {}", feature.name(), e.getMessage());
            } catch (FeatureFlagRegistrationRejectedException e) {
                log.error("Feature flag {} was rejected by the server and will not be retried", feature.name(), e);
                pendingRegistrations.remove(feature);
            }
        }
    }

    private void register(Feature feature) {
        FeatureMetaData metaData = featureProvider.getMetaData(feature);
        FeatureFlagRegistrationV1Request request = FeatureFlagRegistrationV1Request.builder()
                .name(feature.name())
                .owner(owner)
                .label(metaData.getLabel())
                .defaultEnabled(metaData.getDefaultFeatureState().isEnabled())
                .build();

        if (featureServerClient.register(request)) {
            log.info("Registered feature flag: {}", feature.name());
        } else {
            log.debug("Feature flag {} is already registered", feature.name());
        }
    }

    private void runCycle() {
        retryPendingRegistrations();
        refresh();
    }

    private Duration nextDelay() {
        boolean catchingUp = loadedAt == null || !pendingRegistrations.isEmpty();

        if (catchingUp) {
            if (retryBackOffExecution == null) {
                retryBackOffExecution = retryBackOff.start();
            }

            return Duration.ofMillis(retryBackOffExecution.nextBackOff());
        }

        retryBackOffExecution = null;
        long pollIntervalMillis = synchronizer.getPollInterval().toMillis();
        long jitterMillis = (long) (pollIntervalMillis * POLL_JITTER);
        return Duration.ofMillis(pollIntervalMillis + ThreadLocalRandom.current().nextLong(-jitterMillis, jitterMillis + 1));
    }

}
