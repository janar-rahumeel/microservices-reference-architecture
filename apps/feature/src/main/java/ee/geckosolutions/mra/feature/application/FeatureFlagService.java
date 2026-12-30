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
package ee.geckosolutions.mra.feature.application;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import ee.geckosolutions.mra.common.platform.observation.ApplicationService;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.feature.application.exception.FeatureFlagNotFoundException;
import ee.geckosolutions.mra.feature.application.port.FeatureFlagRepository;
import ee.geckosolutions.mra.feature.domain.exception.DuplicateFeatureFlagException;
import ee.geckosolutions.mra.feature.domain.model.FeatureFlag;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@ApplicationService(boundedContext = BoundedContext.FEATURE)
@RequiredArgsConstructor
public class FeatureFlagService {

    private final TransactionTemplate transactionTemplate;
    private final FeatureFlagRepository featureFlagRepository;

    @Transactional(readOnly = true)
    public Optional<FeatureFlag> findByName(String name) {
        return featureFlagRepository.findByName(name);
    }

    @Transactional(readOnly = true)
    public List<String> getAllNames() {
        return featureFlagRepository.findAllNames();
    }

    @Transactional(readOnly = true)
    public List<FeatureFlag> getByOwner(String owner) {
        return featureFlagRepository.findByOwner(owner);
    }

    public FeatureFlagRegistrationResult register(String name, String owner, @Nullable String label, boolean enabledByDefault) {
        try {
            return transactionTemplate.execute(status -> registerOrReregister(name, owner, label, enabledByDefault));
        } catch (DuplicateFeatureFlagException e) {
            return transactionTemplate.execute(status -> registerOrReregister(name, owner, label, enabledByDefault));
        }
    }

    @Transactional
    public void changeState(String name, boolean enabled, @Nullable String strategyId, Map<String, String> strategyParameters) {
        FeatureFlag featureFlag = featureFlagRepository.findByName(name)
                .orElseThrow(() -> new FeatureFlagNotFoundException(name));
        featureFlagRepository.update(featureFlag.changeState(enabled, strategyId, strategyParameters));
    }

    private FeatureFlagRegistrationResult registerOrReregister(
            String name,
            String owner,
            @Nullable String label,
            boolean enabledByDefault) {
        return featureFlagRepository.findByName(name).map(featureFlag -> {
            featureFlagRepository.update(featureFlag.reregister(owner, label, enabledByDefault));
            return FeatureFlagRegistrationResult.ALREADY_REGISTERED;
        }).orElseGet(() -> {
            featureFlagRepository.create(FeatureFlag.register(name, owner, label, enabledByDefault));
            return FeatureFlagRegistrationResult.CREATED;
        });
    }

}
