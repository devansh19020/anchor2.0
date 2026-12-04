package com.devansh.repo.model;

public enum IndexingStatus {

    /** Saved and queued; the worker has not started yet. */
    IMPORTING,

    /** The worker is downloading, parsing or embedding. */
    INDEXING,

    READY,

    FAILED;

    public boolean isInProgress() {
        return this == IMPORTING || this == INDEXING;
    }
}
