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
package ee.geckosolutions.mra.core.context.customer.adapter.out.persistence.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import ee.geckosolutions.mra.common.platform.persistence.AbstractEntity;
import ee.geckosolutions.mra.core.context.customer.domain.model.AddressType;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Audited;
import org.jspecify.annotations.Nullable;

@Table(name = "customer_address")
@Getter
@Setter
@Entity
@Audited
@Audited.Table(
        name = "customer_address_audit",
        changesetIdColumn = "revision_id",
        modificationTypeColumn = "revision_type",
        invalidatingChangesetIdColumn = "revision_end_id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CustomerAddressEntity extends AbstractEntity<UUID> {

    @Id
    @Setter(AccessLevel.NONE)
    @Column(name = "id")
    private UUID id;

    @Setter(AccessLevel.NONE)
    @Column(name = "customer_id", updatable = false)
    private UUID customerId;

    @Setter(AccessLevel.NONE)
    @Column(name = "type", updatable = false)
    @Enumerated(EnumType.STRING)
    private AddressType type;

    @Column(name = "country_code", length = 2)
    private String countryCode;

    @Column(name = "administrative_area")
    @Nullable
    private String administrativeArea;

    @Column(name = "locality")
    @Nullable
    private String locality;

    @Column(name = "address_line_1")
    @Nullable
    private String addressLine1;

    @Column(name = "address_line_2")
    @Nullable
    private String addressLine2;

    @Column(name = "postal_code")
    @Nullable
    private String postalCode;

    @Builder(access = AccessLevel.PUBLIC)
    private CustomerAddressEntity(
            UUID id,
            UUID customerId,
            AddressType type,
            String countryCode,
            String administrativeArea,
            String locality,
            String addressLine1,
            String addressLine2,
            String postalCode) {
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

}
