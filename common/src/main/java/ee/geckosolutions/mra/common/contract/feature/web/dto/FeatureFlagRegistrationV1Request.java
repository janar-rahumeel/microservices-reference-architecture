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

import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Getter
@Builder
@ToString
@Jacksonized
@EqualsAndHashCode
public class FeatureFlagRegistrationV1Request {

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Feature name", example = "CUSTOMER_DELETION")
    @NotBlank
    private final String name;

    @Schema(
            requiredMode = Schema.RequiredMode.REQUIRED,
            description = "spring.application.name of the service that owns the feature",
            example = "core")
    @NotBlank
    private final String owner;

    @Schema(description = "Label of the feature", example = "Customer deletion")
    private final @Nullable String label;

    @Schema(description = "Initial state of the feature, used when it is registered for the first time", example = "false")
    private final boolean defaultEnabled;

}
