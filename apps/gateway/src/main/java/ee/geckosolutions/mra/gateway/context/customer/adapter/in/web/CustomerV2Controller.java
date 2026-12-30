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
package ee.geckosolutions.mra.gateway.context.customer.adapter.in.web;

import java.util.UUID;

import ee.geckosolutions.mra.common.platform.feature.FeatureDisabledException;
import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.common.platform.web.ErrorResponseV2Api;
import ee.geckosolutions.mra.gateway.adapter.in.web.ControllerSupport;
import ee.geckosolutions.mra.gateway.config.ApplicationFeature;
import ee.geckosolutions.mra.gateway.context.customer.adapter.out.api.InternalCustomerV2Client;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.togglz.core.manager.FeatureManager;

@Adapter(direction = AdapterDirection.IN, type = AdapterType.REST, boundedContext = BoundedContext.CUSTOMER)
@RequestMapping("/api/v2/customers")
@ErrorResponseV2Api
@RequiredArgsConstructor
public class CustomerV2Controller implements CustomerV2Api {

    private final InternalCustomerV2Client internalCustomerV2Client;
    private final FeatureManager featureManager;

    @Override
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_READ')")
    @ConcurrencyLimit(
            limitString = "${application.api.customer.search.concurrency-limit:30}",
            policy = ConcurrencyLimit.ThrottlePolicy.REJECT)
    public ResponseEntity<byte[]> search(@RequestParam MultiValueMap<String, String> parameters) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.search(parameters));
    }

    @Override
    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_READ')")
    public ResponseEntity<byte[]> get(@PathVariable UUID id) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.get(id));
    }

    @Override
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_WRITE')")
    public ResponseEntity<byte[]> create(@RequestBody byte[] content) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.create(content));
    }

    @Override
    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_WRITE')")
    public ResponseEntity<byte[]> update(@PathVariable UUID id, @RequestBody byte[] content) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.update(id, content));
    }

    @Override
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_WRITE')")
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<byte[]> delete(@PathVariable UUID id) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.delete(id));
    }

    @Override
    @GetMapping(path = "/{id}/addresses", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_READ')")
    public ResponseEntity<byte[]> getAddresses(@PathVariable UUID id) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.getAddresses(id));
    }

    @Override // TODO Is it used ???
    @GetMapping(path = "/{id}/addresses/{type}", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_READ')")
    public ResponseEntity<byte[]> getAddress(@PathVariable UUID id, @PathVariable String type) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.getAddress(id, type));
    }

    @Override
    @PostMapping(
            path = "/{id}/addresses",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_WRITE')")
    public ResponseEntity<byte[]> createAddress(@PathVariable UUID id, @RequestBody byte[] content) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.createAddress(id, content));
    }

    @Override
    @PutMapping(
            path = "/{id}/addresses/{type}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_WRITE')")
    public ResponseEntity<byte[]> updateAddress(@PathVariable UUID id, @PathVariable String type, @RequestBody byte[] content) {
        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.updateAddress(id, type, content));
    }

    @Override
    @PreAuthorize("hasAuthority('PERMISSION_CUSTOMER_WRITE')")
    @DeleteMapping(path = "/{id}/addresses/{type}")
    public ResponseEntity<byte[]> deleteAddress(@PathVariable UUID id, @PathVariable String type) {
        if (!featureManager.isActive(ApplicationFeature.CUSTOMER_ADDRESS_DELETION)) {
            throw new FeatureDisabledException(ApplicationFeature.CUSTOMER_ADDRESS_DELETION);
        }

        return ControllerSupport.proxyHttpRequest(() -> internalCustomerV2Client.deleteAddress(id, type));
    }

}
