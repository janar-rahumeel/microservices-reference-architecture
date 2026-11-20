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
package ee.geckosolutions.mra.gateway.context.customer.adapter.out.api;

import java.util.UUID;

import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

@Adapter(direction = AdapterDirection.OUT, type = AdapterType.REST_CLIENT, boundedContext = BoundedContext.CUSTOMER)
@HttpExchange(url = "/internal/api/v2/customers")
public interface InternalCustomerV2Client {

    @GetExchange(accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> search(@RequestParam MultiValueMap<String, String> parameters);

    @GetExchange(url = "/{id}", accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> get(@PathVariable UUID id);

    @PostExchange(contentType = MediaType.APPLICATION_JSON_VALUE, accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> create(@RequestBody byte[] content);

    @PutExchange(url = "/{id}", contentType = MediaType.APPLICATION_JSON_VALUE, accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> update(@PathVariable UUID id, @RequestBody byte[] content);

    @DeleteExchange(url = "/{id}", accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> delete(@PathVariable UUID id);

    @GetExchange(url = "/{id}/addresses", accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> getAddresses(@PathVariable UUID id);

    @GetExchange(url = "/{id}/addresses/{type}", accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> getAddress(@PathVariable UUID id, @PathVariable String type);

    @PostExchange(
            url = "/{id}/addresses",
            contentType = MediaType.APPLICATION_JSON_VALUE,
            accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> createAddress(@PathVariable UUID id, @RequestBody byte[] content);

    @PutExchange(
            url = "/{id}/addresses/{type}",
            contentType = MediaType.APPLICATION_JSON_VALUE,
            accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> updateAddress(@PathVariable UUID id, @PathVariable String type, @RequestBody byte[] content);

    @DeleteExchange(url = "/{id}/addresses/{type}", accept = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<byte[]> deleteAddress(@PathVariable UUID id, @PathVariable String type);

}
