package com.devansh.indexing.event;

import java.util.UUID;

/**
 * Published by repo-service (through its outbox) to the
 * {@code repository.events} topic, keyed by repositoryId so that every event
 * for one repository is handled in order on a single partition.
 *
 * <p>{@code generation} increases on each re-index. Status events echo it back
 * so repo-service can ignore updates from an older run.
 *
 * <p>Shared contract with repo-service: keep both copies in sync
 * (see contracts/repository-event.json).
 */
public record RepositoryEvent(
        RepositoryEventType eventType,
        UUID repositoryId,
        UUID userId,
        UUID workspaceId,
        String repositoryUrl,
        String owner,
        String repositoryName,
        String defaultBranch,
        long generation
) {
}
