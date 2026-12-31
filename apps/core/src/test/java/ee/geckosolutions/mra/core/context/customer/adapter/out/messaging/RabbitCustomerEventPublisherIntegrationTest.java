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

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

import ee.geckosolutions.mra.common.contract.customer.messaging.dto.CustomerCreatedEventV1;
import ee.geckosolutions.mra.core.context.customer.application.CustomerService;
import ee.geckosolutions.mra.core.context.customer.domain.model.Customer;
import ee.geckosolutions.mra.core.test.AbstractWebIntegrationTest;
import ee.geckosolutions.mra.core.test.IntegrationTestConfiguration;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.rabbitmq.RabbitMQContainer;

class RabbitCustomerEventPublisherIntegrationTest extends AbstractWebIntegrationTest {

    private static final String INSERT_INTERRUPTED_EVENT_PUBLICATION_SQL = """
            INSERT INTO event_publication
                (id, listener_id, event_type, serialized_event, publication_date, status, completion_attempts)
            VALUES (
                :id,
                'ee.geckosolutions.mra.core.context.customer.application.event.CustomerEventHandler.on(ee.geckosolutions.mra.core.context.customer.domain.event.CustomerCreatedEvent)',
                'ee.geckosolutions.mra.core.context.customer.domain.event.CustomerCreatedEvent',
                :serializedEvent,
                NOW() - INTERVAL '10 minutes',
                'PROCESSING',
                1)
            """;

    @Autowired
    private CustomerService customerService;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    @Autowired
    private RabbitMQContainer rabbitMqContainer;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void beforeEach() {
        await().until(this::countEventPublications, count -> count == 0);
        rabbitAdmin.purgeQueue(IntegrationTestConfiguration.EVENTS_QUEUE_NAME, false);
    }

    @Test
    void testThatEventIsPublishedAfterBrokerOutage() throws Exception {
        // given
        rabbitMqContainer.execInContainer("rabbitmqctl", "stop_app");

        // when
        Customer customer;
        try {
            customer = customerService.createLegalEntityCustomer("Outage Ltd", "14447390");
            await().until(() -> countEventPublications("FAILED"), count -> count == 1);
            await().until(this::oldestEventAge, age -> age > 0);
        } finally {
            rabbitMqContainer.execInContainer("rabbitmqctl", "start_app");
        }

        // then
        Message message = receiveEvent();
        assertThat(rabbitTemplate.getMessageConverter().fromMessage(message))
                .isEqualTo(new CustomerCreatedEventV1(customer.getId()));
        assertThat(UUID.fromString(message.getMessageProperties().getMessageId()).version()).isEqualTo(7);
        await().until(this::countEventPublications, count -> count == 0);
    }

    @Test
    void testThatEventIsNotPublishedWhenTransactionIsRolledBack() {
        // when
        Integer eventPublicationCount = transactionTemplate.execute(transactionStatus -> {
            customerService.createLegalEntityCustomer("Rollback Ltd", "14447391");
            transactionStatus.setRollbackOnly();
            return countEventPublications();
        });

        // then
        assertThat(eventPublicationCount).isEqualTo(1);
        assertThat(countEventPublications()).isZero();
        assertThat(rabbitTemplate.receive(IntegrationTestConfiguration.EVENTS_QUEUE_NAME)).isNull();
    }

    @Test
    void testThatEventInterruptedByInstanceCrashIsPublished() {
        // given
        UUID eventId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();

        // when
        insertInterruptedEventPublication(eventId, customerId);

        // then
        Message message = receiveEvent();
        assertThat(rabbitTemplate.getMessageConverter().fromMessage(message)).isEqualTo(new CustomerCreatedEventV1(customerId));
        assertThat(message.getMessageProperties().getMessageId()).isEqualTo(eventId.toString());
        await().until(this::countEventPublications, count -> count == 0);
    }

    private Message receiveEvent() {
        return await().atMost(Duration.ofSeconds(30))
                .ignoreExceptions()
                .until(() -> rabbitTemplate.receive(IntegrationTestConfiguration.EVENTS_QUEUE_NAME), Objects::nonNull);
    }

    private void insertInterruptedEventPublication(UUID eventId, UUID customerId) {
        jdbcClient.sql(INSERT_INTERRUPTED_EVENT_PUBLICATION_SQL)
                .param("id", UUID.randomUUID())
                .param("serializedEvent", "{\"eventId\":\"" + eventId + "\",\"id\":\"" + customerId + "\"}")
                .update();
    }

    private double oldestEventAge() {
        return meterRegistry.get("application.outbox.oldest.event.age").gauge().value();
    }

    private int countEventPublications() {
        return jdbcClient.sql("SELECT COUNT(*) FROM event_publication").query(Integer.class).single();
    }

    private int countEventPublications(String status) {
        return jdbcClient.sql("SELECT COUNT(*) FROM event_publication WHERE status = ?")
                .param(status)
                .query(Integer.class)
                .single();
    }

}
