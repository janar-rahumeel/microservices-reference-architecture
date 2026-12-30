--liquibase formatted sql

--changeset janar.rahumeel:MRA-20-01-create-revision-table
--comment: Create revision table, one row per audited transaction

CREATE TABLE revision
(
    id         UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_revision PRIMARY KEY (id)
);

COMMENT
ON TABLE revision IS
    'Audit revisions, one per audited transaction';

COMMENT
ON COLUMN revision.id IS
    'Unique revision identifier (UUID v7, time-ordered)';

COMMENT
ON COLUMN revision.created_at IS
    'Timestamp when the record was created';

--changeset janar.rahumeel:MRA-20-02-create-customer-address-table
--comment: Create customer address table

CREATE TABLE customer_address
(
    id                  UUID        NOT NULL,
    customer_id         UUID        NOT NULL,
    type                TEXT        NOT NULL,
    country_code        CHAR(2)     NOT NULL,
    administrative_area TEXT,
    locality            TEXT,
    address_line_1      TEXT,
    address_line_2      TEXT,
    postal_code         TEXT,
    created_at          TIMESTAMPTZ NOT NULL,
    updated_at          TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_customer_address PRIMARY KEY (id),
    CONSTRAINT fk_customer_address_customer
        FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT uq_customer_address_customer_id_type
        UNIQUE (customer_id, type),
    CONSTRAINT chk_customer_address_type
        CHECK (type IN ('CONTACT', 'BILLING'))
);

COMMENT
ON TABLE customer_address IS
    'Customer addresses';

COMMENT
ON COLUMN customer_address.id IS
    'Unique address identifier';

COMMENT
ON COLUMN customer_address.customer_id IS
    'Identifier of the customer to whom the address belongs';

COMMENT
ON COLUMN customer_address.type IS
    'Address type, e.g. CONTACT, BILLING';

COMMENT
ON COLUMN customer_address.country_code IS
    'Country code according to ISO 3166-1 alpha-2';

COMMENT
ON COLUMN customer_address.administrative_area IS
    'First-level administrative division, e.g. state, province, county or region';

COMMENT
ON COLUMN customer_address.locality IS
    'City, town, village or other locality';

COMMENT
ON COLUMN customer_address.address_line_1 IS
    'Primary street address, including street name and building number';

COMMENT
ON COLUMN customer_address.address_line_2 IS
    'Additional address details, e.g. apartment, suite, floor or building';

COMMENT
ON COLUMN customer_address.postal_code IS
    'Postal or ZIP code';

COMMENT
ON COLUMN customer_address.created_at IS
    'Timestamp when the record was created';

COMMENT
ON COLUMN customer_address.updated_at IS
    'Timestamp when the record was last updated';

--changeset janar.rahumeel:MRA-20-03-create-customer-audit-table
--comment: Create customer audit table

CREATE TABLE customer_audit
(
    id                           UUID     NOT NULL,
    revision_id                  UUID     NOT NULL,
    revision_type                SMALLINT NOT NULL,
    revision_end_id              UUID,
    type                         TEXT NOT NULL,
    first_name                   TEXT,
    last_name                    TEXT,
    personal_identification_code TEXT,
    name                         TEXT,
    registration_code            TEXT,
    CONSTRAINT pk_customer_audit PRIMARY KEY (id, revision_id),
    CONSTRAINT fk_customer_audit_revision_id
        FOREIGN KEY (revision_id) REFERENCES revision (id),
    CONSTRAINT fk_customer_audit_revision_end_id
        FOREIGN KEY (revision_end_id) REFERENCES revision (id)
);

CREATE INDEX idx_customer_audit_revision_id
    ON customer_audit (revision_id);

CREATE INDEX idx_customer_audit_revision_end_id
    ON customer_audit (revision_end_id);

--changeset janar.rahumeel:MRA-20-04-create-customer-address-audit-table
--comment: Create customer address audit table

CREATE TABLE customer_address_audit
(
    id                  UUID     NOT NULL,
    revision_id         UUID     NOT NULL,
    revision_type       SMALLINT NOT NULL,
    revision_end_id     UUID,
    customer_id         UUID,
    type                TEXT,
    country_code        CHAR(2),
    administrative_area TEXT,
    locality            TEXT,
    address_line_1      TEXT,
    address_line_2      TEXT,
    postal_code         TEXT,
    CONSTRAINT pk_customer_address_audit PRIMARY KEY (id, revision_id),
    CONSTRAINT fk_customer_address_audit_revision_id
        FOREIGN KEY (revision_id) REFERENCES revision (id),
    CONSTRAINT fk_customer_address_audit_revision_end_id
        FOREIGN KEY (revision_end_id) REFERENCES revision (id)
);

CREATE INDEX idx_customer_address_audit_revision_id
    ON customer_address_audit (revision_id);

CREATE INDEX idx_customer_address_audit_revision_end_id
    ON customer_address_audit (revision_end_id);

CREATE INDEX idx_customer_address_audit_customer_id
    ON customer_address_audit (customer_id);
