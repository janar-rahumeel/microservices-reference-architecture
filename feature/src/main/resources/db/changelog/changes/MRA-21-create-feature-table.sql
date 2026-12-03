--liquibase formatted sql

--changeset janar.rahumeel:MRA-21-01-create-togglz-table
--comment: Create the Togglz feature state table

CREATE TABLE togglz
(
    feature_name    TEXT     NOT NULL,
    feature_enabled SMALLINT NOT NULL,
    strategy_id     TEXT,
    strategy_params TEXT,
    owner           TEXT     NOT NULL,
    metadata        JSONB    NOT NULL,
    CONSTRAINT pk_togglz PRIMARY KEY (feature_name)
);

COMMENT
ON TABLE togglz IS
    'Togglz feature state of every registered feature flag, written by the Togglz console';

COMMENT
ON COLUMN togglz.feature_name IS
    'Togglz feature name, unique across all services';

COMMENT
ON COLUMN togglz.owner IS
    'spring.application.name of the service that registered the flag; not used by Togglz';

COMMENT
ON COLUMN togglz.metadata IS
    'Togglz metadata of the flag, e.g. {"label": "Customer deletion", "enabledByDefault": false, "groups": ["core"]}, shown in the Togglz console; not used by Togglz';

--changeset janar.rahumeel:MRA-21-02-add-togglz-audit-columns
--comment: Add audit columns to the Togglz feature state table

ALTER TABLE togglz
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ADD COLUMN created_by UUID        NOT NULL DEFAULT '00000000-0000-0000-0000-000000000000',
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ADD COLUMN updated_by UUID        NOT NULL DEFAULT '00000000-0000-0000-0000-000000000000';

COMMENT
ON COLUMN togglz.created_at IS
    'Timestamp when the flag was registered';

COMMENT
ON COLUMN togglz.created_by IS
    'User id (Keycloak subject) that registered the flag; 00000000-0000-0000-0000-000000000000 for the system user, e.g. a service registering its flags';

COMMENT
ON COLUMN togglz.updated_at IS
    'Timestamp when the state or metadata of the flag last changed';

COMMENT
ON COLUMN togglz.updated_by IS
    'User id (Keycloak subject) that last changed the state or metadata of the flag; 00000000-0000-0000-0000-000000000000 for the system user';
