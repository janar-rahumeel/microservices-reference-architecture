--liquibase formatted sql

--changeset janar.rahumeel:MRA-31-01-create-event-publication-table
--comment: Create the Spring Modulith event publication table used as the outbox

CREATE TABLE event_publication
(
    id                     UUID        NOT NULL,
    listener_id            TEXT        NOT NULL,
    event_type             TEXT        NOT NULL,
    serialized_event       TEXT        NOT NULL,
    publication_date       TIMESTAMPTZ NOT NULL,
    completion_date        TIMESTAMPTZ,
    status                 TEXT,
    completion_attempts    INT,
    last_resubmission_date TIMESTAMPTZ,
    CONSTRAINT pk_event_publication PRIMARY KEY (id)
);

CREATE INDEX ix_event_publication_publication_date ON event_publication (publication_date);

COMMENT
ON TABLE event_publication IS
    'Domain events not yet confirmed by the message broker, written by Spring Modulith; a row is deleted once its event is published';

COMMENT
ON COLUMN event_publication.listener_id IS
    'Signature of the event listener method that publishes the event';

COMMENT
ON COLUMN event_publication.event_type IS
    'Fully qualified class name of the domain event; renaming the class orphans its unpublished rows';

COMMENT
ON COLUMN event_publication.status IS
    'Spring Modulith publication status, e.g. PUBLISHED, PROCESSING, FAILED, RESUBMITTED';
