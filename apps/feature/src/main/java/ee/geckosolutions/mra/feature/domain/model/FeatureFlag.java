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
package ee.geckosolutions.mra.feature.domain.model;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import ee.geckosolutions.mra.common.domain.AggregateRoot;
import ee.geckosolutions.mra.common.domain.validation.Invariants;
import ee.geckosolutions.mra.feature.domain.exception.FeatureFlagOwnedByOtherException;

import lombok.Getter;
import org.jspecify.annotations.Nullable;

@Getter
public final class FeatureFlag extends AggregateRoot {

    private final String name;
    private final String owner;
    private final FeatureFlagMetadata metadata;
    private final boolean enabled;
    private final @Nullable String strategyId;
    private final Map<String, String> strategyParameters;

    public FeatureFlag(
            String name,
            String owner,
            FeatureFlagMetadata metadata,
            boolean enabled,
            @Nullable String strategyId,
            Map<String, String> strategyParameters) {
        Invariants.check()
                .notBlank("name", name)
                .notBlank("owner", owner)
                .notNull("metadata", metadata)
                .notNull("strategyParameters", strategyParameters)
                .throwIfViolated();
        this.name = name;
        this.owner = owner;
        this.metadata = metadata;
        this.enabled = enabled;
        this.strategyId = strategyId;
        this.strategyParameters = Collections.unmodifiableMap(new TreeMap<>(strategyParameters));
    }

    public static FeatureFlag register(String name, String owner, @Nullable String label, boolean enabledByDefault) {
        return new FeatureFlag(
                name,
                owner,
                FeatureFlagMetadata.of(label, enabledByDefault, owner),
                enabledByDefault,
                null,
                Map.of());
    }

    public boolean isOwnedBy(String service) {
        return owner.equals(service);
    }

    public FeatureFlag reregister(String service, @Nullable String label, boolean enabledByDefault) {
        if (!isOwnedBy(service)) {
            throw new FeatureFlagOwnedByOtherException(name, service);
        }

        return new FeatureFlag(
                name,
                owner,
                FeatureFlagMetadata.of(label, enabledByDefault, owner),
                enabled,
                strategyId,
                strategyParameters);
    }

    public FeatureFlag changeState(boolean enabled, @Nullable String strategyId, Map<String, String> strategyParameters) {
        return new FeatureFlag(name, owner, metadata, enabled, strategyId, strategyParameters);
    }

}
