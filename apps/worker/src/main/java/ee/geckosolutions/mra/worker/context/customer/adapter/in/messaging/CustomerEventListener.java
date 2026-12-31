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
package ee.geckosolutions.mra.worker.context.customer.adapter.in.messaging;

import java.util.UUID;

import ee.geckosolutions.mra.common.contract.customer.messaging.dto.CustomerCreatedEventV1;
import ee.geckosolutions.mra.worker.context.customer.adapter.in.messaging.config.CustomerRabbitConfiguration;
import ee.geckosolutions.mra.worker.context.customer.application.CustomerEventService;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CustomerEventListener {

    private final CustomerEventService customerEventService;

    @RabbitListener(queues = CustomerRabbitConfiguration.EVENTS_QUEUE_NAME)
    public void onCustomerCreated(@Header(AmqpHeaders.MESSAGE_ID) String messageId, CustomerCreatedEventV1 event) {
        customerEventService.handleCustomerCreated(UUID.fromString(messageId), event.id());
    }

}
