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

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

import ee.geckosolutions.mra.common.context.customer.adapter.CustomerRabbitContract;
import ee.geckosolutions.mra.common.contract.customer.messaging.dto.CustomerCreatedEventV1;
import ee.geckosolutions.mra.worker.context.customer.adapter.in.messaging.config.CustomerRabbitConfiguration;
import ee.geckosolutions.mra.worker.context.customer.application.port.ProcessedMessageRepository;
import ee.geckosolutions.mra.worker.test.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = "spring.rabbitmq.template.observation-enabled=false")
class CustomerEventListenerIntegrationTest extends AbstractIntegrationTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @MockitoSpyBean
    private ProcessedMessageRepository processedMessageRepository;

    @Test
    void testThatDuplicateMessageIsProcessedOnce(CapturedOutput capturedOutput) {
        // given
        String messageId = UUID.randomUUID().toString();
        CustomerCreatedEventV1 customerCreatedEventV1 = new CustomerCreatedEventV1(UUID.randomUUID());

        // when
        send(messageId, customerCreatedEventV1);
        send(messageId, customerCreatedEventV1);

        // then
        await().untilAsserted(
                () -> assertThat(capturedOutput).contains("Message " + messageId + " is already processed, skipping"));
        assertThat(capturedOutput).containsOnlyOnce(processedLog(customerCreatedEventV1))
                .containsPattern("\\[" + TRACE_ID + "-[0-9a-f]{16}].*" + processedLog(customerCreatedEventV1));
    }

    @Test
    void testThatMessageIsRetriedAfterFailure(CapturedOutput capturedOutput) {
        // given
        UUID messageId = UUID.randomUUID();
        CustomerCreatedEventV1 customerCreatedEventV1 = new CustomerCreatedEventV1(UUID.randomUUID());
        doThrow(new DataAccessResourceFailureException("Database is unavailable")).doCallRealMethod()
                .when(processedMessageRepository)
                .register(eq(messageId), any());

        // when
        send(messageId.toString(), customerCreatedEventV1);

        // then
        await().atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> assertThat(capturedOutput).containsOnlyOnce(processedLog(customerCreatedEventV1)));
    }

    @Test
    void testThatMessageIsDeadLetteredWhenRetriesAreExhausted() {
        // given
        UUID messageId = UUID.randomUUID();
        doThrow(new DataAccessResourceFailureException("Database is unavailable")).when(processedMessageRepository)
                .register(eq(messageId), any());

        // when
        send(messageId.toString(), new CustomerCreatedEventV1(UUID.randomUUID()));

        // then
        assertThat(receiveDeadLetter().getMessageProperties().getMessageId()).isEqualTo(messageId.toString());
        verify(processedMessageRepository, times(6)).register(eq(messageId), any());
    }

    @Test
    void testThatMalformedMessageIsDeadLetteredWithoutRetry() {
        // given
        String messageId = UUID.randomUUID().toString();
        Message malformedMessage = MessageBuilder.withBody("malformed".getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(messageId)
                .build();

        // when
        rabbitTemplate.send(
                CustomerRabbitContract.CUSTOMER_EXCHANGE_NAME,
                CustomerRabbitContract.RoutingKeys.CUSTOMER_CREATED_EVENT,
                malformedMessage);

        // then
        assertThat(receiveDeadLetter().getMessageProperties().getMessageId()).isEqualTo(messageId);
        verify(processedMessageRepository, never()).register(eq(UUID.fromString(messageId)), any());
    }

    private Message receiveDeadLetter() {
        return await().atMost(Duration.ofSeconds(20))
                .until(
                        () -> rabbitTemplate.receive(CustomerRabbitConfiguration.EVENTS_DEAD_LETTER_QUEUE_NAME),
                        Objects::nonNull);
    }

    private void send(String messageId, CustomerCreatedEventV1 customerCreatedEventV1) {
        rabbitTemplate.convertAndSend(
                CustomerRabbitContract.CUSTOMER_EXCHANGE_NAME,
                CustomerRabbitContract.RoutingKeys.CUSTOMER_CREATED_EVENT,
                customerCreatedEventV1,
                message -> {
                    message.getMessageProperties().setMessageId(messageId);
                    message.getMessageProperties().setHeader("traceparent", "00-" + TRACE_ID + "-00f066aa0ba902b9-01");
                    return message;
                });
    }

    private String processedLog(CustomerCreatedEventV1 customerCreatedEventV1) {
        return "new customer has been created - " + customerCreatedEventV1.id();
    }

}
