package com.devansh.repo.event;

/**
 * What a {@link RepositoryEvent} asks the indexing worker to do.
 * Shared contract with indexing-worker: keep both copies in sync.
 */
public enum RepositoryEventType {

    /** Index the repository (first import or re-index). */
    INDEX_REQUESTED,

    /** Remove the repository's vectors and workspace files. */
    DELETE_REQUESTED
}
