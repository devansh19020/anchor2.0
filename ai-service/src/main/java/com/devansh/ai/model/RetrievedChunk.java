package com.devansh.ai.model;

/**
 * A chunk returned by vector search, built from the metadata the indexing
 * worker writes (ChromaDocumentMapper there).
 *
 * @param path      repository-relative path, e.g. src/main/java/App.java
 * @param startLine first line, 1-based; null for chunks without line data
 * @param endLine   last line, inclusive; null for chunks without line data
 * @param symbol    class, method or heading the chunk belongs to; may be null
 * @param score     cosine similarity, 1 = identical direction
 */
public record RetrievedChunk(
        String content,
        double score,
        String workspaceId,
        String chunkId,
        String path,
        Integer startLine,
        Integer endLine,
        String symbol,
        String language,
        String packageName
) {

    /** Citation for the chunk: path:Lstart-Lend, or just the path. */
    public String location() {
        if (startLine == null || endLine == null) {
            return path;
        }
        return path + ":L" + startLine + "-" + endLine;
    }
}
