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
package ee.geckosolutions.mra.feature.adapter.out.persistence;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.feature.adapter.out.persistence.entity.FeatureFlagEntity;
import ee.geckosolutions.mra.feature.adapter.out.persistence.entity.FeatureFlagMetadataJson;
import ee.geckosolutions.mra.feature.adapter.out.persistence.repository.FeatureFlagJpaRepository;
import ee.geckosolutions.mra.feature.application.exception.FeatureFlagNotFoundException;
import ee.geckosolutions.mra.feature.application.port.FeatureFlagRepository;
import ee.geckosolutions.mra.feature.domain.exception.DuplicateFeatureFlagException;
import ee.geckosolutions.mra.feature.domain.model.FeatureFlag;
import ee.geckosolutions.mra.feature.domain.model.FeatureFlagMetadata;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.togglz.core.repository.util.DefaultMapSerializer;
import org.togglz.core.repository.util.MapSerializer;
import org.togglz.core.util.Strings;

@Adapter(direction = AdapterDirection.OUT, type = AdapterType.JPA, boundedContext = BoundedContext.FEATURE)
@Repository
@RequiredArgsConstructor
public class PostgresFeatureFlagRepository implements FeatureFlagRepository {

    private static final MapSerializer STRATEGY_PARAMS_SERIALIZER = DefaultMapSerializer.multiline();

    private final FeatureFlagJpaRepository featureFlagJpaRepository;

    @Override
    public Optional<FeatureFlag> findByName(String name) {
        return featureFlagJpaRepository.findById(name).map(PostgresFeatureFlagRepository::toDomain);
    }

    @Override
    public List<String> findAllNames() {
        return featureFlagJpaRepository.findAllNames();
    }

    @Override
    public List<FeatureFlag> findByOwner(String owner) {
        return featureFlagJpaRepository.findAllByOwnerOrderByName(owner)
                .stream()
                .map(PostgresFeatureFlagRepository::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public FeatureFlag create(FeatureFlag featureFlag) {
        FeatureFlagEntity featureFlagEntity = FeatureFlagEntity.builder()
                .name(featureFlag.getName())
                .enabled(featureFlag.isEnabled())
                .strategyId(featureFlag.getStrategyId())
                .strategyParams(serialize(featureFlag.getStrategyParameters()))
                .owner(featureFlag.getOwner())
                .metadata(toJson(featureFlag.getMetadata()))
                .build();

        try {
            return toDomain(featureFlagJpaRepository.saveAndFlush(featureFlagEntity));
        } catch (DataIntegrityViolationException e) {
            DuplicateFeatureFlagException duplicateFeatureFlagException = new DuplicateFeatureFlagException(
                    featureFlag.getName());
            duplicateFeatureFlagException.initCause(e);
            throw duplicateFeatureFlagException;
        }
    }

    @Override
    @Transactional
    public void update(FeatureFlag featureFlag) {
        FeatureFlagEntity featureFlagEntity = featureFlagJpaRepository.findById(featureFlag.getName())
                .orElseThrow(() -> new FeatureFlagNotFoundException(featureFlag.getName()));
        featureFlagEntity.setEnabled(featureFlag.isEnabled());
        featureFlagEntity.setStrategyId(featureFlag.getStrategyId());
        featureFlagEntity.setStrategyParams(serialize(featureFlag.getStrategyParameters()));
        featureFlagEntity.setMetadata(toJson(featureFlag.getMetadata()));
    }

    private static FeatureFlag toDomain(FeatureFlagEntity featureFlagEntity) {
        FeatureFlagMetadataJson metadata = featureFlagEntity.getMetadata();
        Map<String, String> strategyParameters = featureFlagEntity.getStrategyParams() == null
                ? Map.of()
                : STRATEGY_PARAMS_SERIALIZER.deserialize(featureFlagEntity.getStrategyParams());
        return new FeatureFlag(
                featureFlagEntity.getName(),
                featureFlagEntity.getOwner(),
                new FeatureFlagMetadata(metadata.label(), metadata.enabledByDefault(), metadata.groups()),
                featureFlagEntity.isEnabled(),
                featureFlagEntity.getStrategyId(),
                strategyParameters);
    }

    private static FeatureFlagMetadataJson toJson(FeatureFlagMetadata metadata) {
        return new FeatureFlagMetadataJson(metadata.label(), metadata.enabledByDefault(), metadata.groups());
    }

    private static @Nullable String serialize(Map<String, String> strategyParameters) {
        return Strings.trimToNull(STRATEGY_PARAMS_SERIALIZER.serialize(strategyParameters));
    }

}
