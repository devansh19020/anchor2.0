package com.devansh.repo.event;

import java.util.UUID;

import com.devansh.repo.model.Repository;

/**
 * Sent through the outbox to the {@code repository.events} topic, keyed by
 * repositoryId so every event for one repository is handled in order.
 *
 * <p>Shared contract with indexing-worker: keep both copies in sync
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

    public static RepositoryEvent of(RepositoryEventType type, Repository repository) {
        return new RepositoryEvent(
                type,
                repository.getId(),
                repository.getUserId(),
                repository.getWorkspaceId(),
                repository.getRepositoryUrl(),
                repository.getOwner(),
                repository.getRepositoryName(),
                repository.getDefaultBranch(),
                repository.getIndexGeneration()
        );
    }
}
