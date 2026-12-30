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
package ee.geckosolutions.mra.gateway.context.customer.adapter.out.api.config;

import ee.geckosolutions.mra.common.platform.http.ServiceClientGroups;
import ee.geckosolutions.mra.gateway.context.customer.adapter.out.api.InternalCustomerV1Client;
import ee.geckosolutions.mra.gateway.context.customer.adapter.out.api.InternalCustomerV2Client;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;

@Configuration(proxyBeanMethods = false)
@ImportHttpServices(
        group = ServiceClientGroups.CORE,
        types = { InternalCustomerV1Client.class, InternalCustomerV2Client.class })
public class CustomerRestClientConfiguration {
}
