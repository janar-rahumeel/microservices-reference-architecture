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
package ee.geckosolutions.mra.core.context.customer.adapter.in.web;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import jakarta.validation.Valid;

import ee.geckosolutions.mra.common.contract.customer.web.dto.AbstractCustomerV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.AbstractCustomerV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerAddressV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerAddressV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerSearchPageV2Response;
import ee.geckosolutions.mra.common.contract.customer.web.dto.LegalEntityCustomerV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.NewCustomerAddressV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.PersonCustomerV2Request;
import ee.geckosolutions.mra.common.platform.feature.FeatureDisabledException;
import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.common.platform.web.ErrorResponseV2Api;
import ee.geckosolutions.mra.common.platform.web.ResourceHeaders;
import ee.geckosolutions.mra.core.config.ApplicationFeature;
import ee.geckosolutions.mra.core.context.customer.adapter.in.web.dto.CustomerSearchFilterV2Request;
import ee.geckosolutions.mra.core.context.customer.application.CustomerAddressService;
import ee.geckosolutions.mra.core.context.customer.application.CustomerService;
import ee.geckosolutions.mra.core.context.customer.application.exception.CustomerAddressNotFoundException;
import ee.geckosolutions.mra.core.context.customer.domain.model.AddressType;
import ee.geckosolutions.mra.core.context.customer.domain.model.Customer;
import ee.geckosolutions.mra.core.context.customer.domain.model.CustomerAddress;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.togglz.core.manager.FeatureManager;

@Adapter(direction = AdapterDirection.IN, type = AdapterType.REST, boundedContext = BoundedContext.CUSTOMER)
@RequestMapping(value = "/internal/api/v2/customers")
@ErrorResponseV2Api
@RequiredArgsConstructor
public class CustomerV2Controller {

    private final FeatureManager featureManager;
    private final CustomerService customerService;
    private final CustomerAddressService customerAddressService;
    private final CustomerV2WebMapper customerV2WebMapper;

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CustomerSearchPageV2Response> search(
            @ModelAttribute CustomerSearchFilterV2Request customerSearchFilterV2Request,
            Pageable pageable) {
        Page<Customer> page = customerService.searchCustomers(
                customerSearchFilterV2Request.getPartialName(),
                customerSearchFilterV2Request.getPartialCode(),
                pageable);
        CustomerSearchPageV2Response response = customerV2WebMapper.toCustomerSearchPageV2(page);
        return ResponseEntity.ok(response);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AbstractCustomerV2> create(@Valid @RequestBody AbstractCustomerV2Request customerV2Request) {
        Customer customer = createCustomer(customerV2Request);
        AbstractCustomerV2 customerV2 = customerV2WebMapper.toCustomerV2(customer);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(ResourceHeaders.RESOURCE_ID, customer.getId().toString())
                .body(customerV2);
    }

    private Customer createCustomer(AbstractCustomerV2Request customerV2Request) {
        if (customerV2Request instanceof PersonCustomerV2Request personCustomerV2Request) {
            return customerService.createPersonCustomer(
                    personCustomerV2Request.getFirstName(),
                    personCustomerV2Request.getLastName(),
                    personCustomerV2Request.getPersonalIdentificationCode());
        }

        LegalEntityCustomerV2Request legalEntityCustomerV2Request = (LegalEntityCustomerV2Request) customerV2Request;
        return customerService.createLegalEntityCustomer(
                legalEntityCustomerV2Request.getName(),
                legalEntityCustomerV2Request.getRegistrationCode());
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AbstractCustomerV2> update(
            @PathVariable UUID id,
            @Valid @RequestBody AbstractCustomerV2Request customerV2Request) {
        Customer customer = updateCustomer(id, customerV2Request);
        return ResponseEntity.ok(customerV2WebMapper.toCustomerV2(customer));
    }

    private Customer updateCustomer(UUID id, AbstractCustomerV2Request customerV2Request) {
        if (customerV2Request instanceof PersonCustomerV2Request personCustomerV2Request) {
            return customerService.updatePersonCustomer(
                    id,
                    personCustomerV2Request.getFirstName(),
                    personCustomerV2Request.getLastName(),
                    personCustomerV2Request.getPersonalIdentificationCode());
        }

        LegalEntityCustomerV2Request legalEntityV2 = (LegalEntityCustomerV2Request) customerV2Request;
        return customerService.updateLegalEntityCustomer(id, legalEntityV2.getName(), legalEntityV2.getRegistrationCode());
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AbstractCustomerV2> get(@PathVariable UUID id) {
        AbstractCustomerV2 customerV2 = customerV2WebMapper.toCustomerV2(customerService.getById(id));
        return ResponseEntity.ok(customerV2);
    }

    @GetMapping(value = "/{id}/addresses", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<CustomerAddressV2>> getAddresses(@PathVariable UUID id) {
        List<CustomerAddress> addresses = customerAddressService.getByCustomerId(id);
        return ResponseEntity.ok(customerV2WebMapper.toAddressesV2(addresses));
    }

    @GetMapping(value = "/{id}/addresses/{type}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CustomerAddressV2> getAddress(@PathVariable UUID id, @PathVariable String type) {
        CustomerAddress address = customerAddressService.getByCustomerIdAndType(id, resolveAddressType(id, type));
        return ResponseEntity.ok(customerV2WebMapper.toAddressV2(address));
    }

    @PostMapping(
            value = "/{id}/addresses",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CustomerAddressV2> createAddress(
            @PathVariable UUID id,
            @Valid @RequestBody NewCustomerAddressV2Request newCustomerAddressV2Request) {
        CustomerAddress customerAddress = customerAddressService
                .create(id, customerV2WebMapper.toCustomerAddressCommand(newCustomerAddressV2Request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(ResourceHeaders.RESOURCE_ID, toPathSegment(customerAddress.getType()))
                .body(customerV2WebMapper.toAddressV2(customerAddress));
    }

    @PutMapping(
            value = "/{id}/addresses/{type}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CustomerAddressV2> updateAddress(
            @PathVariable UUID id,
            @PathVariable String type,
            @Valid @RequestBody CustomerAddressV2Request customerAddressV2Request) {
        CustomerAddress customerAddress = customerAddressService.update(
                id,
                customerV2WebMapper.toCustomerAddressCommand(resolveAddressType(id, type), customerAddressV2Request));
        return ResponseEntity.ok(customerV2WebMapper.toAddressV2(customerAddress));
    }

    @DeleteMapping("/{id}/addresses/{type}")
    public ResponseEntity<Void> deleteAddress(@PathVariable UUID id, @PathVariable String type) {
        customerAddressService.delete(id, resolveAddressType(id, type));
        return ResponseEntity.noContent().build();
    }

    private static AddressType resolveAddressType(UUID customerId, String pathSegment) {
        return Arrays.stream(AddressType.values())
                .filter(addressType -> toPathSegment(addressType).equals(pathSegment))
                .findFirst()
                .orElseThrow(() -> new CustomerAddressNotFoundException(customerId, pathSegment));
    }

    private static String toPathSegment(AddressType addressType) {
        return addressType.name().toLowerCase(Locale.ROOT);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        if (!featureManager.isActive(ApplicationFeature.CUSTOMER_DELETION)) {
            throw new FeatureDisabledException(ApplicationFeature.CUSTOMER_DELETION);
        }

        customerService.delete(id);
        return ResponseEntity.noContent().build();
    }

}
