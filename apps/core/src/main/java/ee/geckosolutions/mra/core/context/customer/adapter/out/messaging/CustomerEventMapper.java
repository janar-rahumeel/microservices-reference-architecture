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
package ee.geckosolutions.mra.core.context.customer.adapter.out.messaging;

import ee.geckosolutions.mra.common.contract.customer.messaging.dto.CustomerCreatedEventV1;
import ee.geckosolutions.mra.common.contract.customer.messaging.dto.CustomerUpdatedEventV1;
import ee.geckosolutions.mra.core.context.customer.domain.event.CustomerCreatedEvent;
import ee.geckosolutions.mra.core.context.customer.domain.event.CustomerUpdatedEvent;

import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, builder = @Builder(disableBuilder = true))
public abstract class CustomerEventMapper {

    public abstract CustomerCreatedEventV1 toCustomerCreatedEventV1(CustomerCreatedEvent customerCreatedEvent);

    public abstract CustomerUpdatedEventV1 toCustomerUpdatedEventV1(CustomerUpdatedEvent customerUpdatedEvent);

}
