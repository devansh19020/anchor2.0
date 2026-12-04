-- Baseline: the repositories table as Hibernate ddl-auto=update created it
-- before Flyway was introduced.
--
-- Existing installations have that table in the public schema. Move it
-- (with its data) into this service's schema; fresh databases create it.

DO $$
BEGIN
    IF to_regclass('public.repositories') IS NOT NULL
       AND to_regclass('${flyway:defaultSchema}.repositories') IS NULL THEN
        ALTER TABLE public.repositories SET SCHEMA ${flyway:defaultSchema};
    END IF;
END
$$;

CREATE TABLE IF NOT EXISTS repositories (
    id                 uuid         NOT NULL PRIMARY KEY,
    user_id            uuid         NOT NULL,
    workspace_id       uuid         NOT NULL,
    repository_url     varchar(255) NOT NULL,
    owner              varchar(255) NOT NULL,
    repository_name    varchar(255) NOT NULL,
    description        varchar(255),
    default_branch     varchar(255),
    language           varchar(255),
    private_repository boolean      NOT NULL,
    created_at         timestamp(6) NOT NULL,
    indexing_status    varchar(255) NOT NULL
);
