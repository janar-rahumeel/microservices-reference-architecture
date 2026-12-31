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

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import ee.geckosolutions.mra.common.context.customer.adapter.CustomerRabbitContract;
import ee.geckosolutions.mra.common.domain.DomainEvent;
import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.core.config.ApplicationProperties;
import ee.geckosolutions.mra.core.context.customer.application.exception.CustomerEventPublishingException;
import ee.geckosolutions.mra.core.context.customer.application.port.CustomerEventPublisher;
import ee.geckosolutions.mra.core.context.customer.domain.event.CustomerCreatedEvent;
import ee.geckosolutions.mra.core.context.customer.domain.event.CustomerUpdatedEvent;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Adapter(direction = AdapterDirection.OUT, type = AdapterType.RABBITMQ, boundedContext = BoundedContext.CUSTOMER)
@Component
@RequiredArgsConstructor
public class RabbitCustomerEventPublisher implements CustomerEventPublisher {

    private final ApplicationProperties applicationProperties;
    private final CustomerEventMapper customerEventMapper;
    private final RabbitTemplate rabbitTemplate;

    @Override
    public void publish(CustomerCreatedEvent customerCreatedEvent) {
        send(
                CustomerRabbitContract.RoutingKeys.CUSTOMER_CREATED_EVENT,
                customerCreatedEvent,
                customerEventMapper.toCustomerCreatedEventV1(customerCreatedEvent));
    }

    @Override
    public void publish(CustomerUpdatedEvent customerUpdatedEvent) {
        send(
                CustomerRabbitContract.RoutingKeys.CUSTOMER_UPDATED_EVENT,
                customerUpdatedEvent,
                customerEventMapper.toCustomerUpdatedEventV1(customerUpdatedEvent));
    }

    private void send(String routingKey, DomainEvent<?> domainEvent, Object payload) {
        String eventId = domainEvent.eventId().toString();
        CorrelationData correlationData = new CorrelationData(eventId);
        try {
            rabbitTemplate.convertAndSend(CustomerRabbitContract.CUSTOMER_EXCHANGE_NAME, routingKey, payload, message -> {
                message.getMessageProperties().setMessageId(eventId);
                return message;
            }, correlationData);
        } catch (AmqpException e) {
            throw new CustomerEventPublishingException("Event " + eventId + " could not be sent", e);
        }
        awaitConfirm(correlationData);
    }

    private void awaitConfirm(CorrelationData correlationData) {
        Duration confirmTimeout = applicationProperties.getOutbox().getConfirmTimeout();
        try {
            CorrelationData.Confirm confirm = correlationData.getFuture().get(confirmTimeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!confirm.ack()) {
                throw new CustomerEventPublishingException(
                        "Event " + correlationData.getId() + " was rejected: " + confirm.reason());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CustomerEventPublishingException("Interrupted while publishing event " + correlationData.getId(), e);
        } catch (ExecutionException | TimeoutException e) {
            throw new CustomerEventPublishingException("Event " + correlationData.getId() + " was not confirmed", e);
        }
    }

}
