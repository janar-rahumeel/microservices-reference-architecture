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

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.StreamSupport;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;

import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.core.context.customer.adapter.out.persistence.entity.CustomerEntity;
import ee.geckosolutions.mra.core.context.customer.adapter.out.persistence.repository.CustomerAddressJpaRepository;
import ee.geckosolutions.mra.core.context.customer.adapter.out.persistence.repository.CustomerJpaRepository;
import ee.geckosolutions.mra.core.context.customer.application.exception.CustomerNotFoundException;
import ee.geckosolutions.mra.core.context.customer.application.port.CustomerRepository;
import ee.geckosolutions.mra.core.context.customer.domain.model.Customer;
import ee.geckosolutions.mra.core.context.customer.domain.model.CustomerType;
import ee.geckosolutions.mra.core.context.customer.domain.model.LegalEntityCustomer;
import ee.geckosolutions.mra.core.context.customer.domain.model.PersonCustomer;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Adapter(direction = AdapterDirection.OUT, type = AdapterType.JPA, boundedContext = BoundedContext.CUSTOMER)
@Repository
@RequiredArgsConstructor
public class PostgresCustomerRepository implements CustomerRepository {

    private final CustomerJpaRepository customerJpaRepository;
    private final CustomerAddressJpaRepository customerAddressJpaRepository;

    @Override
    public Page<Customer> findBy(@Nullable String partialName, @Nullable Long partialCode, Pageable pageable) {
        Specification<CustomerEntity> specification = Specification
                .allOf(hasNamePattern(partialName), hasCodePattern(partialCode), hasSort(pageable.getSort()));
        return customerJpaRepository.findAll(specification, PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()))
                .map(PostgresCustomerRepository::toDomain);
    }

    private Specification<CustomerEntity> hasNamePattern(@Nullable String partialName) {
        if (StringUtils.isBlank(partialName)) {
            return Specification.unrestricted();
        }

        String pattern = "%" + partialName.toLowerCase(Locale.ROOT) + "%";
        return (root, query, builder) -> builder.or(
                builder.like(builder.lower(root.get("firstName")), pattern),
                builder.like(builder.lower(root.get("lastName")), pattern),
                builder.like(builder.lower(root.get("name")), pattern));
    }

    private Specification<CustomerEntity> hasCodePattern(@Nullable Long partialCode) {
        if (partialCode == null) {
            return Specification.unrestricted();
        }

        String pattern = "%" + partialCode + "%";
        return (root, query, builder) -> builder.or(
                builder.like(root.get("personalIdentificationCode"), pattern),
                builder.like(root.get("registrationCode"), pattern));
    }

    private static Specification<CustomerEntity> hasSort(Sort sort) {
        if (sort.isUnsorted()) {
            return Specification.unrestricted();
        }

        return (root, query, builder) -> {
            query.orderBy(StreamSupport.stream(sort.spliterator(), false).map(sortOrder -> {
                Expression<String> expression = switch (sortOrder.getProperty()) {
                case "name" -> customerName(root, builder);
                case "code" -> customerCode(root, builder);
                default -> throw new IllegalArgumentException("Unsupported customer sort property: " + sortOrder.getProperty());
                };

                if (sortOrder.isAscending()) {
                    return builder.asc(expression);
                }

                return builder.desc(expression);
            }).toList());
            return null;
        };
    }

    private static Expression<String> customerName(Root<CustomerEntity> root, CriteriaBuilder builder) {
        return builder.<String> selectCase()
                .when(
                        builder.equal(root.get("type"), CustomerType.PERSON),
                        builder.concat(
                                builder.concat(builder.coalesce(root.get("firstName"), ""), " "),
                                builder.coalesce(root.get("lastName"), "")))
                .otherwise(builder.coalesce(root.get("name"), ""));
    }

    private static Expression<String> customerCode(Root<CustomerEntity> root, CriteriaBuilder builder) {
        return builder.<String> selectCase()
                .when(
                        builder.equal(root.get("type"), CustomerType.PERSON),
                        builder.coalesce(root.get("personalIdentificationCode"), ""))
                .otherwise(builder.coalesce(root.get("registrationCode"), ""));
    }

    @Override
    public Optional<Customer> findById(UUID id) {
        return customerJpaRepository.findById(id).map(PostgresCustomerRepository::toDomain);
    }

    @Override
    public boolean personExistsByPersonalIdentificationCode(String personalIdentificationCode) {
        return customerJpaRepository.existsByPersonalIdentificationCode(personalIdentificationCode);
    }

    @Override
    public boolean legalEntityExistsByRegistrationCode(String registrationCode) {
        return customerJpaRepository.existsByRegistrationCode(registrationCode);
    }

    @Override
    public boolean personExistsByPersonalIdentificationCodeAndIdNot(String personalIdentificationCode, UUID id) {
        return customerJpaRepository.existsByPersonalIdentificationCodeAndIdNot(personalIdentificationCode, id);
    }

    @Override
    public boolean legalEntityExistsByRegistrationCodeAndIdNot(String registrationCode, UUID id) {
        return customerJpaRepository.existsByRegistrationCodeAndIdNot(registrationCode, id);
    }

    @Override
    public Customer create(Customer customer) {
        CustomerEntity customerEntity = toEntity(customer);
        return toDomain(customerJpaRepository.save(customerEntity));
    }

    @Override
    public Customer update(Customer customer) {
        CustomerEntity customerEntity = customerJpaRepository.findById(customer.getId())
                .orElseThrow(() -> new CustomerNotFoundException(customer.getId()));

        if (customer instanceof PersonCustomer personCustomer) {
            customerEntity.setFirstName(personCustomer.getFirstName());
            customerEntity.setLastName(personCustomer.getLastName());
            customerEntity.setPersonalIdentificationCode(personCustomer.getPersonalIdentificationCode());
        } else if (customer instanceof LegalEntityCustomer legalEntityCustomer) {
            customerEntity.setName(legalEntityCustomer.getName());
            customerEntity.setRegistrationCode(legalEntityCustomer.getRegistrationCode());
        } else {
            throw new IllegalArgumentException("Unsupported customer type: " + customer.getClass().getName());
        }

        return toDomain(customerJpaRepository.save(customerEntity));
    }

    private static CustomerEntity toEntity(Customer customer) {
        CustomerEntity.CustomerEntityBuilder customerEntityBuilder = CustomerEntity.builder()
                .id(customer.getId())
                .type(customer.getType());

        if (customer instanceof PersonCustomer personCustomer) {
            return customerEntityBuilder.firstName(personCustomer.getFirstName())
                    .lastName(personCustomer.getLastName())
                    .personalIdentificationCode(personCustomer.getPersonalIdentificationCode())
                    .build();
        }

        if (customer instanceof LegalEntityCustomer legalEntityCustomer) {
            return customerEntityBuilder.name(legalEntityCustomer.getName())
                    .registrationCode(legalEntityCustomer.getRegistrationCode())
                    .build();
        }

        throw new IllegalArgumentException("Unsupported customer type: " + customer.getClass().getName());
    }

    private static Customer toDomain(CustomerEntity entity) {
        if (entity.getType() == CustomerType.PERSON) {
            return new PersonCustomer(
                    entity.getId(),
                    entity.getFirstName(),
                    entity.getLastName(),
                    entity.getPersonalIdentificationCode());
        }

        if (entity.getType() == CustomerType.LEGAL_ENTITY) {
            return new LegalEntityCustomer(entity.getId(), entity.getName(), entity.getRegistrationCode());
        }

        throw new IllegalArgumentException("Unsupported customer type in persistence: " + entity.getType());
    }

    @Override
    public void delete(UUID id) {
        CustomerEntity customerEntity = customerJpaRepository.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
        customerAddressJpaRepository.deleteAll(customerAddressJpaRepository.findAllByCustomerIdOrderByType(id));
        customerJpaRepository.delete(customerEntity);
    }

}
