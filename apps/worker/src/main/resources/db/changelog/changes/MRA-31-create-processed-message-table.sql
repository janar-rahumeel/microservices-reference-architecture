--liquibase formatted sql

--changeset janar.rahumeel:MRA-31-01-create-processed-message-table
--comment: Create the table of processed messages used to skip duplicate deliveries

CREATE TABLE processed_message
(
    message_id    UUID        NOT NULL,
    consumer_name TEXT        NOT NULL,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_processed_message PRIMARY KEY (message_id, consumer_name)
);

CREATE INDEX ix_processed_message_processed_at ON processed_message (processed_at);

COMMENT
ON TABLE processed_message IS
    'Messages already processed by this service, a repeated delivery of the same message is skipped';

COMMENT
ON COLUMN processed_message.message_id IS
    'AMQP message id, the event id of the domain event';

COMMENT
ON COLUMN processed_message.consumer_name IS
    'Consumer that processed the message; several consumers of one service process the same message independently';

COMMENT
ON COLUMN processed_message.processed_at IS
    'Timestamp when the message was processed; rows older than the retention period are deleted';
