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
package ee.geckosolutions.mra.feature.adapter.out.persistence.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import ee.geckosolutions.mra.common.platform.persistence.AbstractEntity;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.NumericBooleanConverter;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.LastModifiedBy;

@Table(name = "togglz")
@Getter
@Setter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FeatureFlagEntity extends AbstractEntity<String> {

    @Id
    @Setter(AccessLevel.NONE)
    @Column(name = "feature_name")
    private String name;

    @Column(name = "feature_enabled")
    @Convert(converter = NumericBooleanConverter.class)
    private boolean enabled;

    @Column(name = "strategy_id")
    private @Nullable String strategyId;

    @Column(name = "strategy_params")
    private @Nullable String strategyParams;

    @Setter(AccessLevel.NONE)
    @Column(name = "owner", updatable = false)
    private String owner;

    @Column(name = "metadata")
    @JdbcTypeCode(SqlTypes.JSON)
    private FeatureFlagMetadataJson metadata;

    @Setter(AccessLevel.NONE)
    @Column(name = "created_by", updatable = false)
    @CreatedBy
    private UUID createdBy;

    @Setter(AccessLevel.NONE)
    @Column(name = "updated_by")
    @LastModifiedBy
    private UUID updatedBy;

    @Builder(access = AccessLevel.PUBLIC)
    private FeatureFlagEntity(
            String name,
            boolean enabled,
            @Nullable String strategyId,
            @Nullable String strategyParams,
            String owner,
            FeatureFlagMetadataJson metadata) {
        this.name = name;
        this.enabled = enabled;
        this.strategyId = strategyId;
        this.strategyParams = strategyParams;
        this.owner = owner;
        this.metadata = metadata;
    }

    @Override
    public String getId() {
        return name;
    }

}
