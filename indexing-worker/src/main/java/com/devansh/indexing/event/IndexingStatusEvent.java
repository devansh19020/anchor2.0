package com.devansh.indexing.event;

import java.time.Instant;
import java.util.UUID;

import com.devansh.indexing.model.IndexingStatus;

/**
 * Published by the worker to the {@code repository.indexing-status} topic,
 * keyed by repositoryId. repo-service consumes it and stores the status in
 * Postgres, which is the source of truth.
 *
 * <p>Shared contract with repo-service: keep both copies in sync
 * (see contracts/indexing-status-event.json).
 */
public record IndexingStatusEvent(
        UUID repositoryId,
        long generation,
        IndexingStatus status,
        String message,
        Instant updatedAt
) {
}
