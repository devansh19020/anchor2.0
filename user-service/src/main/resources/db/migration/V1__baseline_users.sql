-- Baseline: the users table as Hibernate ddl-auto=update created it before
-- Flyway was introduced.
--
-- Existing installations have that table in the public schema. Move it
-- (with its data) into this service's schema; fresh databases create it.

DO $$
BEGIN
    IF to_regclass('public.users') IS NOT NULL
       AND to_regclass('${flyway:defaultSchema}.users') IS NULL THEN
        ALTER TABLE public.users SET SCHEMA ${flyway:defaultSchema};
    END IF;
END
$$;

CREATE TABLE IF NOT EXISTS users (
    id         uuid         NOT NULL PRIMARY KEY,
    name       varchar(255) NOT NULL,
    email      varchar(255) NOT NULL,
    password   varchar(255) NOT NULL,
    role       varchar(255) NOT NULL,
    created_at timestamp(6) NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

-- Emails are compared case-insensitively since Phase 1
CREATE INDEX IF NOT EXISTS idx_users_email_lower ON users (lower(email));
