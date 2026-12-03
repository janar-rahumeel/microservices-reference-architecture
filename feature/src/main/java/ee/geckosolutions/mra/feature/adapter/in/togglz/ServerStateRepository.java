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
package ee.geckosolutions.mra.feature.adapter.in.togglz;

import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.feature.application.FeatureFlagService;
import ee.geckosolutions.mra.feature.domain.model.FeatureFlag;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.togglz.core.Feature;
import org.togglz.core.repository.FeatureState;
import org.togglz.core.repository.StateRepository;
import org.togglz.core.util.Strings;

@Adapter(direction = AdapterDirection.IN, type = AdapterType.SPI, boundedContext = BoundedContext.FEATURE)
@Component
@RequiredArgsConstructor
public class ServerStateRepository implements StateRepository {

    private final FeatureFlagService featureFlagService;

    @Override
    public @Nullable FeatureState getFeatureState(Feature feature) {
        return featureFlagService.findByName(feature.name())
                .map(featureFlag -> toFeatureState(feature, featureFlag))
                .orElse(null);
    }

    private static FeatureState toFeatureState(Feature feature, FeatureFlag featureFlag) {
        FeatureState featureState = new FeatureState(feature, featureFlag.isEnabled());

        if (featureFlag.getStrategyId() != null) {
            featureState.setStrategyId(featureFlag.getStrategyId());
        }

        featureFlag.getStrategyParameters().forEach(featureState::setParameter);
        return featureState;
    }

    @Override
    public void setFeatureState(FeatureState featureState) {
        featureFlagService.changeState(
                featureState.getFeature().name(),
                featureState.isEnabled(),
                Strings.trimToNull(featureState.getStrategyId()),
                featureState.getParameterMap());
    }

}
