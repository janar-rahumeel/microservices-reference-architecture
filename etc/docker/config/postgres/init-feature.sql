CREATE ROLE feature_liquibase WITH LOGIN PASSWORD 'feature_liquibase-secret';
CREATE ROLE feature WITH LOGIN PASSWORD 'feature-secret';

CREATE DATABASE feature OWNER feature_liquibase;
REVOKE ALL ON DATABASE feature FROM PUBLIC;
GRANT CONNECT ON DATABASE feature TO feature;

\connect feature

CREATE SCHEMA liquibase AUTHORIZATION feature_liquibase;

ALTER SCHEMA public OWNER TO feature_liquibase;
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO feature;

ALTER DEFAULT PRIVILEGES FOR ROLE feature_liquibase IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO feature;
ALTER DEFAULT PRIVILEGES FOR ROLE feature_liquibase IN SCHEMA public
    GRANT USAGE, SELECT, UPDATE ON SEQUENCES TO feature;
