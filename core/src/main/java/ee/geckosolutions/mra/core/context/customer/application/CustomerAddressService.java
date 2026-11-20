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
package ee.geckosolutions.mra.core.context.customer.application;

import java.util.List;
import java.util.UUID;

import ee.geckosolutions.mra.common.platform.observation.ApplicationService;
import ee.geckosolutions.mra.core.context.customer.application.command.CustomerAddressCommand;
import ee.geckosolutions.mra.core.context.customer.application.exception.CustomerAddressNotFoundException;
import ee.geckosolutions.mra.core.context.customer.application.exception.CustomerNotFoundException;
import ee.geckosolutions.mra.core.context.customer.application.port.CustomerAddressRepository;
import ee.geckosolutions.mra.core.context.customer.application.port.CustomerRepository;
import ee.geckosolutions.mra.core.context.customer.domain.exception.DuplicateCustomerAddressException;
import ee.geckosolutions.mra.core.context.customer.domain.model.AddressType;
import ee.geckosolutions.mra.core.context.customer.domain.model.CustomerAddress;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@ApplicationService
@RequiredArgsConstructor
public class CustomerAddressService {

    private final CustomerRepository customerRepository;
    private final CustomerAddressRepository customerAddressRepository;

    @Transactional(readOnly = true)
    public List<CustomerAddress> getByCustomerId(UUID customerId) {
        requireCustomer(customerId);
        return customerAddressRepository.findByCustomerId(customerId);
    }

    @Transactional(readOnly = true)
    public CustomerAddress getByCustomerIdAndType(UUID customerId, AddressType type) {
        requireCustomer(customerId);
        return customerAddressRepository.findByCustomerIdAndType(customerId, type)
                .orElseThrow(() -> new CustomerAddressNotFoundException(customerId, type));
    }

    @Transactional
    public CustomerAddress create(UUID customerId, CustomerAddressCommand command) {
        requireCustomer(customerId);

        if (customerAddressRepository.findByCustomerIdAndType(customerId, command.type()).isPresent()) {
            throw new DuplicateCustomerAddressException(customerId, command.type());
        }

        CustomerAddress address = CustomerAddress.createNew(
                customerId,
                command.type(),
                command.countryCode(),
                command.administrativeArea(),
                command.locality(),
                command.addressLine1(),
                command.addressLine2(),
                command.postalCode());
        return customerAddressRepository.save(address);
    }

    @Transactional
    public CustomerAddress update(UUID customerId, CustomerAddressCommand command) {
        requireCustomer(customerId);

        CustomerAddress address = customerAddressRepository.findByCustomerIdAndType(customerId, command.type())
                .orElseThrow(() -> new CustomerAddressNotFoundException(customerId, command.type()))
                .withDetails(
                        command.countryCode(),
                        command.administrativeArea(),
                        command.locality(),
                        command.addressLine1(),
                        command.addressLine2(),
                        command.postalCode());
        return customerAddressRepository.save(address);
    }

    @Transactional
    public void delete(UUID customerId, AddressType type) {
        requireCustomer(customerId);

        if (!customerAddressRepository.deleteByCustomerIdAndType(customerId, type)) {
            throw new CustomerAddressNotFoundException(customerId, type);
        }
    }

    private void requireCustomer(UUID customerId) {
        customerRepository.findById(customerId).orElseThrow(() -> new CustomerNotFoundException(customerId));
    }

}
