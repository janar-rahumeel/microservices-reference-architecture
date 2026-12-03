--liquibase formatted sql

--changeset janar.rahumeel:MRA-21-01-create-togglz-table
--comment: Create the Togglz feature state table

CREATE TABLE togglz
(
    feature_name    TEXT     NOT NULL,
    feature_enabled SMALLINT NOT NULL,
    strategy_id     TEXT,
    strategy_params TEXT,
    CONSTRAINT pk_togglz PRIMARY KEY (feature_name)
);

COMMENT
ON TABLE togglz IS
    'Togglz feature state of the flags owned by this service';

COMMENT
ON COLUMN togglz.feature_name IS
    'Togglz feature name';

COMMENT
ON COLUMN togglz.feature_enabled IS
    '1 when the flag is enabled, 0 otherwise';

COMMENT
ON COLUMN togglz.strategy_id IS
    'Togglz activation strategy id, null for none';

COMMENT
ON COLUMN togglz.strategy_params IS
    'Togglz activation strategy parameters';
