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
package ee.geckosolutions.mra.core.context.customer.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.core.context.customer.adapter.out.persistence.entity.CustomerAddressEntity;
import ee.geckosolutions.mra.core.context.customer.adapter.out.persistence.repository.CustomerAddressJpaRepository;
import ee.geckosolutions.mra.core.context.customer.application.port.CustomerAddressRepository;
import ee.geckosolutions.mra.core.context.customer.domain.model.AddressType;
import ee.geckosolutions.mra.core.context.customer.domain.model.CustomerAddress;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Adapter(direction = AdapterDirection.OUT, type = AdapterType.JPA, boundedContext = BoundedContext.CUSTOMER)
@Repository
@RequiredArgsConstructor
public class PostgresCustomerAddressRepository implements CustomerAddressRepository {

    private final CustomerAddressJpaRepository customerAddressJpaRepository;

    @Override
    public List<CustomerAddress> findByCustomerId(UUID customerId) {
        return customerAddressJpaRepository.findAllByCustomerIdOrderByType(customerId)
                .stream()
                .map(PostgresCustomerAddressRepository::toDomain)
                .toList();
    }

    @Override
    public Optional<CustomerAddress> findByCustomerIdAndType(UUID customerId, AddressType type) {
        return customerAddressJpaRepository.findByCustomerIdAndType(customerId, type)
                .map(PostgresCustomerAddressRepository::toDomain);
    }

    @Override
    public CustomerAddress save(CustomerAddress customerAddress) {
        CustomerAddressEntity entity = customerAddressJpaRepository.findById(customerAddress.getId())
                .map(existing -> apply(existing, customerAddress))
                .orElseGet(() -> toEntity(customerAddress));
        return toDomain(customerAddressJpaRepository.save(entity));
    }

    @Override
    public boolean deleteByCustomerIdAndType(UUID customerId, AddressType type) {
        Optional<CustomerAddressEntity> entity = customerAddressJpaRepository.findByCustomerIdAndType(customerId, type);
        entity.ifPresent(customerAddressJpaRepository::delete);
        return entity.isPresent();
    }

    private static CustomerAddressEntity apply(CustomerAddressEntity entity, CustomerAddress address) {
        entity.setCountryCode(address.getCountryCode());
        entity.setAdministrativeArea(address.getAdministrativeArea());
        entity.setLocality(address.getLocality());
        entity.setAddressLine1(address.getAddressLine1());
        entity.setAddressLine2(address.getAddressLine2());
        entity.setPostalCode(address.getPostalCode());
        return entity;
    }

    private static CustomerAddressEntity toEntity(CustomerAddress address) {
        return CustomerAddressEntity.builder()
                .id(address.getId())
                .customerId(address.getCustomerId())
                .type(address.getType())
                .countryCode(address.getCountryCode())
                .administrativeArea(address.getAdministrativeArea())
                .locality(address.getLocality())
                .addressLine1(address.getAddressLine1())
                .addressLine2(address.getAddressLine2())
                .postalCode(address.getPostalCode())
                .build();
    }

    private static CustomerAddress toDomain(CustomerAddressEntity entity) {
        return new CustomerAddress(
                entity.getId(),
                entity.getCustomerId(),
                entity.getType(),
                entity.getCountryCode(),
                entity.getAdministrativeArea(),
                entity.getLocality(),
                entity.getAddressLine1(),
                entity.getAddressLine2(),
                entity.getPostalCode());
    }

}
