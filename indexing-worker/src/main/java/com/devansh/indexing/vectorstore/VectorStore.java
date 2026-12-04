package com.devansh.indexing.vectorstore;

import java.util.List;
import java.util.UUID;

import com.devansh.indexing.model.CodeChunk;

public interface VectorStore {

    /**
     * Makes the given chunks the workspace's complete contents: upserts them
     * (ids are deterministic, so a re-run overwrites rather than duplicates),
     * then deletes the workspace's vectors from any other run. The previous
     * vectors stay searchable until the new ones are written.
     *
     * @param runId unique id of this indexing run
     */
    void replaceWorkspace(UUID workspaceId, String runId, List<CodeChunk> chunks);

    /** Removes every vector of the workspace. */
    void deleteWorkspace(UUID workspaceId);

}
