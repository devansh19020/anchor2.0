package com.devansh.indexing.event;

/**
 * What a {@link RepositoryEvent} asks the worker to do.
 * Shared contract with repo-service: keep both copies in sync.
 */
public enum RepositoryEventType {

    /** Index the repository (first import or re-index). */
    INDEX_REQUESTED,

    /** Remove the repository's vectors and workspace files. */
    DELETE_REQUESTED
}
