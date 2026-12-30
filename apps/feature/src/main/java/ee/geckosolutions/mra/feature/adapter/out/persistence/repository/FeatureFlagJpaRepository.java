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
package ee.geckosolutions.mra.feature.adapter.out.persistence.repository;

import java.util.List;

import ee.geckosolutions.mra.feature.adapter.out.persistence.entity.FeatureFlagEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FeatureFlagJpaRepository extends JpaRepository<FeatureFlagEntity, String> {

    @Query("SELECT f.name FROM FeatureFlagEntity f ORDER BY f.name")
    List<String> findAllNames();

    List<FeatureFlagEntity> findAllByOwnerOrderByName(String owner);

}
