package com.devansh.repo.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Published by the indexing worker to {@code repository.indexing-status}.
 *
 * <p>Shared contract with indexing-worker: keep both copies in sync
 * (see contracts/indexing-status-event.json).
 */
public record IndexingStatusEvent(
        UUID repositoryId,
        long generation,
        String status,
        String message,
        Instant updatedAt
) {
}
