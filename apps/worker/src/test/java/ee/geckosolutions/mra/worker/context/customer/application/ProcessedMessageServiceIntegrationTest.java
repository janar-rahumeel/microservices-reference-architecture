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

import java.util.List;
import java.util.UUID;

import ee.geckosolutions.mra.worker.test.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class ProcessedMessageServiceIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private ProcessedMessageService processedMessageService;

    @Test
    void testThatOnlyExpiredMessagesAreDeleted() {
        // given
        UUID expiredMessageId = insertProcessedMessage(31);
        UUID retainedMessageId = insertProcessedMessage(29);

        // when
        processedMessageService.deleteExpired();

        // then
        List<UUID> messageIds = jdbcClient.sql("SELECT message_id FROM processed_message").query(UUID.class).list();
        assertThat(messageIds).contains(retainedMessageId).doesNotContain(expiredMessageId);
    }

    private UUID insertProcessedMessage(int ageInDays) {
        UUID messageId = UUID.randomUUID();
        jdbcClient.sql("INSERT INTO processed_message VALUES (?, 'test', NOW() - MAKE_INTERVAL(days => ?))")
                .params(messageId, ageInDays)
                .update();
        return messageId;
    }

}
