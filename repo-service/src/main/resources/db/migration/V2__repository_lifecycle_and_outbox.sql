-- Repository lifecycle: Postgres is the source of truth for indexing status,
-- repositories are unique per user, and events go out through an outbox.

ALTER TABLE repositories ALTER COLUMN description TYPE varchar(1000);

-- Normalised owner/name (lowercase): the identity of a GitHub repository.
-- URLs were compared as raw strings before, so .../repo, .../repo.git and
-- .../Repo could all be imported separately.
ALTER TABLE repositories ADD COLUMN repository_key varchar(255);
UPDATE repositories SET repository_key = lower(owner || '/' || repository_name);

-- Keep only the newest import of each repository per user
DELETE FROM repositories older
USING repositories newer
WHERE older.user_id = newer.user_id
  AND older.repository_key = newer.repository_key
  AND (older.created_at, older.id) < (newer.created_at, newer.id);

ALTER TABLE repositories ALTER COLUMN repository_key SET NOT NULL;
ALTER TABLE repositories
    ADD CONSTRAINT uk_repositories_user_repository UNIQUE (user_id, repository_key);

-- Status reported by the indexing worker. index_generation increases on
-- every re-index; status events from an older generation are ignored.
ALTER TABLE repositories ADD COLUMN status_message varchar(1000);
ALTER TABLE repositories ADD COLUMN status_updated_at timestamp(6) with time zone;
ALTER TABLE repositories ADD COLUMN index_generation bigint NOT NULL DEFAULT 1;

CREATE INDEX IF NOT EXISTS idx_repositories_user_id ON repositories (user_id);
CREATE INDEX IF NOT EXISTS idx_repositories_workspace_id ON repositories (workspace_id);

-- Transactional outbox: written in the same transaction as the change it
-- announces, then relayed to Kafka by OutboxRelay.
CREATE TABLE outbox_events (
    id           uuid                        NOT NULL PRIMARY KEY,
    topic        varchar(255)                NOT NULL,
    event_key    varchar(255)                NOT NULL,
    payload      text                        NOT NULL,
    created_at   timestamp(6) with time zone NOT NULL,
    published_at timestamp(6) with time zone,
    attempts     integer                     NOT NULL DEFAULT 0,
    last_error   varchar(1000)
);

CREATE INDEX idx_outbox_events_unpublished
    ON outbox_events (created_at)
    WHERE published_at IS NULL;

-- Private repositories are no longer supported (they were indexed with the
-- server's GitHub token). Do not index them again.
UPDATE repositories
SET indexing_status = 'FAILED',
    status_message = 'Private repositories are no longer supported',
    status_updated_at = now()
WHERE private_repository;

-- Index format v2 (line-aware chunks, cosine distance) lives in a new
-- Chroma collection, so every other repository must be indexed again.
-- Queue that through the outbox. The topic name matches
-- repo.topics.repository-events.
UPDATE repositories
SET indexing_status = 'IMPORTING',
    status_message = 'Queued for re-indexing after an upgrade',
    status_updated_at = now(),
    index_generation = index_generation + 1
WHERE NOT private_repository;

INSERT INTO outbox_events (id, topic, event_key, payload, created_at)
SELECT gen_random_uuid(),
       'repository.events',
       id::text,
       json_build_object(
           'eventType', 'INDEX_REQUESTED',
           'repositoryId', id,
           'userId', user_id,
           'workspaceId', workspace_id,
           'repositoryUrl', repository_url,
           'owner', owner,
           'repositoryName', repository_name,
           'defaultBranch', default_branch,
           'generation', index_generation
       )::text,
       now()
FROM repositories
WHERE NOT private_repository;
