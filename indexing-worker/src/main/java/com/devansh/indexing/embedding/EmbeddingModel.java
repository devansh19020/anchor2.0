package com.devansh.indexing.embedding;

import java.util.List;

import com.devansh.indexing.model.CodeChunk;

public interface EmbeddingModel {

    /**
     * Embeds every chunk's embedding content in one request and sets the
     * resulting vector on each chunk. Callers keep batches within the
     * provider's per-request limit.
     */
    void embedAll(List<CodeChunk> chunks);

}
