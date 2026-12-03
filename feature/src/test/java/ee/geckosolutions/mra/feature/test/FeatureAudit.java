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
package ee.geckosolutions.mra.feature.test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

public record FeatureAudit(Instant createdAt, UUID createdBy, Instant updatedAt, UUID updatedBy) {

    public static FeatureAudit find(JdbcClient jdbcClient, String featureName) {
        return jdbcClient.sql("SELECT created_at, created_by, updated_at, updated_by FROM togglz WHERE feature_name = :name")
                .param("name", featureName)
                .query(
                        (resultSet, rowNumber) -> new FeatureAudit(
                                resultSet.getObject("created_at", OffsetDateTime.class).toInstant(),
                                resultSet.getObject("created_by", UUID.class),
                                resultSet.getObject("updated_at", OffsetDateTime.class).toInstant(),
                                resultSet.getObject("updated_by", UUID.class)))
                .single();
    }

}
