-- The repositories table as Hibernate ddl-auto=update created it in public,
-- before Flyway, with the data problems V2 has to handle.
CREATE TABLE public.repositories (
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

INSERT INTO public.repositories VALUES
  -- Same repository imported twice by one user (raw URL comparison): keep the newer
  ('10000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-00000000000a',
   'b0000000-0000-0000-0000-000000000001', 'https://github.com/Octo/Repo', 'Octo', 'Repo',
   null, 'main', 'Java', false, '2026-01-01 10:00:00', 'READY'),
  ('10000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-00000000000a',
   'b0000000-0000-0000-0000-000000000002', 'https://github.com/octo/repo.git', 'octo', 'repo',
   null, 'main', 'Java', false, '2026-01-02 10:00:00', 'IMPORTING'),
  -- A private repository imported before they were rejected
  ('10000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-00000000000a',
   'b0000000-0000-0000-0000-000000000003', 'https://github.com/octo/secret', 'octo', 'secret',
   null, 'main', null, true, '2026-01-03 10:00:00', 'READY');
