package com.devansh.indexing.chunking;

/**
 * A chunk produced by a strategy, before ids and embeddings are attached.
 *
 * @param startLine first line, 1-based
 * @param endLine   last line, 1-based and inclusive
 * @param content   the text of exactly those lines
 * @param symbol    class, method or heading the lines belong to; may be null
 */
public record ChunkSpan(
        int startLine,
        int endLine,
        String content,
        String symbol
) {
}
