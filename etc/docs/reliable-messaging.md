# Reliable Messaging

## 1. Purpose

This document describes how domain events travel from a business transaction to their consumers without being lost, and what publishers, consumers and operators have to take care of.

## 2. Delivery Guarantees

| Guarantee | Provided |
|---|---|
| A committed change is published | Yes, also after a broker outage or a service crash |
| A rolled back change is not published | Yes |
| Delivery | At least once, duplicates are possible |
| Order | Not guaranteed, a retried event can arrive after a newer one |

Events therefore carry identifiers rather than state. A consumer that needs the current data asks the owning service.

## 3. Publishing

1. The aggregate raises a domain event with a unique event id (UUIDv7)
2. Spring Modulith stores the event in the `event_publication` table, in the same transaction as the business change (transactional outbox)
3. After the commit the event is sent asynchronously, so a slow broker does not delay the API response
4. The publisher waits for the broker's confirmation. The row is deleted only when the broker has accepted the message
5. A failed event is sent again every 30 seconds until it succeeds. An event left behind by a crashed instance counts as failed after 5 minutes

The event id is sent as the AMQP `message_id` and stays the same on every attempt.

Several instances can resubmit at the same time. A row is claimed before it is sent; in a rare race an event is sent twice, which consumers have to handle anyway.

An event without a bound queue is confirmed and dropped by the broker. This is intended, because a publisher does not know its subscribers. A new consumer has to declare its queue before it can receive events.

## 4. Consuming

1. The consumer inserts the message id into its `processed_message` table and does its work in the same transaction
2. A message id that already exists is skipped
3. A failed message is retried by the broker 5 times with a growing delay (5 to 25 seconds), then moved to the dead letter queue
4. A message that cannot be read is moved to the dead letter queue immediately

The table protects database work only. A call to another system cannot be rolled back, so it needs its own protection, for example an idempotency key derived from the message id.

## 5. Broker Policy

Retries and dead lettering are configured as a policy in `etc/docker/config/rabbitmq/definitions.json`, not as queue arguments. A policy can be changed at any time, while changed arguments of an existing queue make its declaration fail.

Every consumer queue needs:

- its own dead letter queue, named `<queue>.dlq` and bound to the `mra.dlx` exchange with its own name as the routing key
- its own policy with that routing key

## 6. Operations

| Alert | Meaning | Action |
|---|---|---|
| Dead Letter Queue Messages | A message failed on every attempt | Fix the cause, then replay the messages |
| Outbox Oldest Event Age | An event has been waiting for more than 5 minutes | Check the broker and the logs of the publishing service |

Replay a dead letter queue by moving its messages back to the original queue. In the RabbitMQ management UI this is *Move messages* on the queue page, which requires the shovel plugin.

## 7. Changing Events

Domain events are not versioned, only the publishing service reads them. They are still a storage format: the outbox keeps the event as JSON together with its class name and the signature of its listener method. A release that changes an event also has to handle the rows written by the previous release:

| Change | Rows of the previous release |
|---|---|
| Add a field | Can be sent, the field is `null` |
| Remove or rename a field | Cannot be sent, unknown fields are rejected |
| Change the type of a field | Cannot be sent if the stored value does not fit the new type |
| Rename or move the class or its listener method | Cannot be sent |

Release a breaking change in one of these ways:

- **Empty outbox:** stop publishing, wait until `event_publication` has no rows and deploy. Enough when all instances are stopped during the upgrade
- **Two releases:** required for rolling updates, where old and new instances share the table. The first release adds the new field or class, writes only the new one and still accepts the old one. The second release removes the old one when no rows use it anymore. Until the first rollout is complete, old instances cannot read new rows; new instances send them