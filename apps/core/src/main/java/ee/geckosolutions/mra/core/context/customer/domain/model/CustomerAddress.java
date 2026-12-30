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
package ee.geckosolutions.mra.core.context.customer.domain.model;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import ee.geckosolutions.mra.common.domain.identifier.UuidV7;
import ee.geckosolutions.mra.common.domain.validation.Invariants;

import lombok.Getter;
import org.jspecify.annotations.Nullable;

@Getter
public class CustomerAddress {

    private static final Set<String> ISO_COUNTRY_CODES = Set.of(Locale.getISOCountries());

    private final UUID id;
    private final UUID customerId;
    private final AddressType type;
    private final String countryCode;
    @Nullable
    private final String administrativeArea;
    @Nullable
    private final String locality;
    @Nullable
    private final String addressLine1;
    @Nullable
    private final String addressLine2;
    @Nullable
    private final String postalCode;

    public CustomerAddress(
            UUID id,
            UUID customerId,
            AddressType type,
            String countryCode,
            @Nullable String administrativeArea,
            @Nullable String locality,
            @Nullable String addressLine1,
            @Nullable String addressLine2,
            @Nullable String postalCode) {
        Invariants.check()
                .notNull("id", id)
                .notNull("customerId", customerId)
                .notNull("type", type)
                .notBlank("countryCode", countryCode)
                .that(
                        countryCode.isBlank() || ISO_COUNTRY_CODES.contains(countryCode),
                        "countryCode",
                        "validation.country-code")
                .throwIfViolated();
        this.id = id;
        this.customerId = customerId;
        this.type = type;
        this.countryCode = countryCode;
        this.administrativeArea = administrativeArea;
        this.locality = locality;
        this.addressLine1 = addressLine1;
        this.addressLine2 = addressLine2;
        this.postalCode = postalCode;
    }

    public static CustomerAddress createNew(
            UUID customerId,
            AddressType type,
            String countryCode,
            @Nullable String administrativeArea,
            @Nullable String locality,
            @Nullable String addressLine1,
            @Nullable String addressLine2,
            @Nullable String postalCode) {
        return new CustomerAddress(
                UuidV7.generate(),
                customerId,
                type,
                countryCode,
                administrativeArea,
                locality,
                addressLine1,
                addressLine2,
                postalCode);
    }

    public CustomerAddress withDetails(
            String countryCode,
            @Nullable String administrativeArea,
            @Nullable String locality,
            @Nullable String addressLine1,
            @Nullable String addressLine2,
            @Nullable String postalCode) {
        return new CustomerAddress(
                id,
                customerId,
                type,
                countryCode,
                administrativeArea,
                locality,
                addressLine1,
                addressLine2,
                postalCode);
    }

}
