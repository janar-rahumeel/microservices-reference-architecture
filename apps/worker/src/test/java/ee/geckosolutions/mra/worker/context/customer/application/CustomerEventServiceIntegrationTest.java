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

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import ee.geckosolutions.mra.worker.test.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(OutputCaptureExtension.class)
class CustomerEventServiceIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private CustomerEventService customerEventService;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void testThatConcurrentDuplicateMessageIsProcessedOnce(CapturedOutput capturedOutput) throws Exception {
        // given
        UUID messageId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();

        // when
        CompletableFuture<Void> duplicateFuture = transactionTemplate.execute(transactionStatus -> {
            customerEventService.handleCustomerCreated(messageId, customerId);
            CompletableFuture<Void> completableFuture = CompletableFuture
                    .runAsync(() -> customerEventService.handleCustomerCreated(messageId, customerId));
            await().until(this::countBlockedTransactions, count -> count == 1);
            return completableFuture;
        });
        duplicateFuture.get(10, TimeUnit.SECONDS);

        // then
        assertThat(capturedOutput).containsOnlyOnce("new customer has been created - " + customerId)
                .containsOnlyOnce("Message " + messageId + " is already processed, skipping");
    }

    private int countBlockedTransactions() {
        return jdbcClient.sql("SELECT COUNT(*) FROM pg_locks WHERE NOT granted").query(Integer.class).single();
    }

}
