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
package ee.geckosolutions.mra.worker.context.customer.application;

import java.util.UUID;

import ee.geckosolutions.mra.common.platform.observation.ApplicationService;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.worker.context.customer.application.port.ProcessedMessageRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@ApplicationService(boundedContext = BoundedContext.CUSTOMER)
@RequiredArgsConstructor
public class CustomerEventService {

    private static final String CUSTOMER_CREATED_CONSUMER_NAME = "customer-created";

    private final ProcessedMessageRepository processedMessageRepository;

    @Transactional
    public void handleCustomerCreated(UUID messageId, UUID customerId) {
        if (!processedMessageRepository.register(messageId, CUSTOMER_CREATED_CONSUMER_NAME)) {
            log.info("Message {} is already processed, skipping", messageId);
            return;
        }

        log.info("Do something reasonable when a new customer has been created - {}", customerId);
    }

}
