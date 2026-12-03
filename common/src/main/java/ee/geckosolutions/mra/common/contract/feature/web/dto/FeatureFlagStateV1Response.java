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
package ee.geckosolutions.mra.common.contract.feature.web.dto;

import java.util.Map;
import java.util.TreeMap;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Getter
@ToString
@EqualsAndHashCode
public class FeatureFlagStateV1Response {

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Togglz feature name", example = "CUSTOMER_DELETION")
    private final String name;

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Whether the feature is enabled", example = "true")
    private final boolean enabled;

    @Schema(description = "Activation strategy id; the feature is active for everyone when missing", example = "username")
    private final @Nullable String strategyId;

    @Schema(
            requiredMode = Schema.RequiredMode.REQUIRED,
            description = "Parameters of the activation strategy",
            example = "{\"users\": \"chuck\"}")
    private final Map<String, String> parameters;

    @Builder
    @Jacksonized
    private FeatureFlagStateV1Response(
            String name,
            boolean enabled,
            @Nullable String strategyId,
            @Nullable Map<String, String> parameters) {
        this.name = name;
        this.enabled = enabled;
        this.strategyId = strategyId;
        this.parameters = parameters == null ? Map.of() : new TreeMap<>(parameters);
    }

}
