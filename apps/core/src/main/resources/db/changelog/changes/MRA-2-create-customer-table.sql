--liquibase formatted sql

--changeset janar.rahumeel:MRA-2-01-create-customer-table
--comment: Create customer table
CREATE TABLE customer
(
    id                           UUID DEFAULT uuidv7(),
    type                         TEXT NOT NULL,
    first_name                   TEXT,
    last_name                    TEXT,
    personal_identification_code TEXT,
    name                         TEXT,
    registration_code            TEXT,
    CONSTRAINT pk_customer PRIMARY KEY (id)
);

ALTER TABLE customer
    ADD CONSTRAINT uq_customer_personal_identification_code UNIQUE (personal_identification_code);

ALTER TABLE customer
    ADD CONSTRAINT uq_customer_registration_code UNIQUE (registration_code);

ALTER TABLE customer
    ADD CONSTRAINT ck_customer_fields_by_type CHECK (
        (type = 'PERSON'
            AND first_name IS NOT NULL
            AND last_name IS NOT NULL
            AND personal_identification_code IS NOT NULL
            AND name IS NULL
            AND registration_code IS NULL)
        OR (type = 'LEGAL_ENTITY'
            AND name IS NOT NULL
            AND registration_code IS NOT NULL
            AND first_name IS NULL
            AND last_name IS NULL
            AND personal_identification_code IS NULL)
    );
