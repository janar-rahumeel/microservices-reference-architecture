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

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.feature.application.FeatureFlagService;
import ee.geckosolutions.mra.feature.domain.model.FeatureFlag;
import ee.geckosolutions.mra.feature.domain.model.FeatureFlagMetadata;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.togglz.core.Feature;
import org.togglz.core.metadata.FeatureMetaData;
import org.togglz.core.metadata.property.PropertyFeatureMetaData;
import org.togglz.core.spi.FeatureProvider;
import org.togglz.core.util.NamedFeature;

@Adapter(direction = AdapterDirection.IN, type = AdapterType.SPI, boundedContext = BoundedContext.FEATURE)
@Component
@RequiredArgsConstructor
public class ServerFeatureProvider implements FeatureProvider {

    private final FeatureFlagService featureFlagService;

    @Override
    public Set<Feature> getFeatures() {
        return featureFlagService.getAllNames()
                .stream()
                .map(name -> (Feature) new NamedFeature(name))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Override
    public @Nullable FeatureMetaData getMetaData(Feature feature) {
        return featureFlagService.findByName(feature.name())
                .map(FeatureFlag::getMetadata)
                .map(metadata -> new PropertyFeatureMetaData(feature, toSpecification(metadata)))
                .orElse(null);
    }

    private static String toSpecification(FeatureFlagMetadata metadata) {
        String label = metadata.label() == null ? "" : metadata.label().replace(';', ',');
        return label + ";" + metadata.enabledByDefault() + ";" + String.join(",", metadata.groups());
    }

}
