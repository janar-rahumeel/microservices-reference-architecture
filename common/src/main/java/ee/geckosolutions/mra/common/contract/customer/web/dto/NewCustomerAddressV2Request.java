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
package ee.geckosolutions.mra.common.contract.customer.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

@Getter
@Builder
@Jacksonized
public class NewCustomerAddressV2Request {

    @Schema(description = "Address type; at most one address per type and customer is allowed", example = "CONTACT")
    @NotNull
    private final AddressTypeV2 type;

    @Schema(description = "Country code according to ISO 3166-1 alpha-2", example = "EE")
    @NotBlank
    private final String countryCode;

    @Schema(
            description = "First-level administrative division, e.g. state, province, county or region",
            example = "Harju maakond")
    private final String administrativeArea;

    @Schema(description = "City, town, village or other locality", example = "Tallinn")
    private final String locality;

    @Schema(description = "Primary street address", example = "Pärnu mnt. 10")
    private final String addressLine1;

    @Schema(description = "Additional address details", example = "Apartment 5")
    private final String addressLine2;

    @Schema(description = "Postal or ZIP code", example = "10148")
    private final String postalCode;

}
