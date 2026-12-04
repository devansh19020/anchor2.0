package com.devansh.indexing.model;

import java.util.UUID;

/**
 * One embedded unit of a source file: a contiguous range of lines.
 */
public class CodeChunk {

    private String id;
    private UUID workspaceId;
    private SourceFile sourceFile;
    private String content;
    private int chunkIndex;
    private int startLine;
    private int endLine;
    private String symbol;
    private VectorEmbedding embedding;
    private String embeddingContent;

    public CodeChunk() {
    }

    private CodeChunk(Builder builder) {
        this.id = builder.id;
        this.workspaceId = builder.workspaceId;
        this.sourceFile = builder.sourceFile;
        this.content = builder.content;
        this.chunkIndex = builder.chunkIndex;
        this.startLine = builder.startLine;
        this.endLine = builder.endLine;
        this.symbol = builder.symbol;
        this.embedding = builder.embedding;
        this.embeddingContent = builder.embeddingContent;
    }

    public String getId() {
        return id;
    }

    public UUID getWorkspaceId() {
        return workspaceId;
    }

    public SourceFile getSourceFile() {
        return sourceFile;
    }

    public String getContent() {
        return content;
    }

    public int getChunkIndex() {
        return chunkIndex;
    }

    /** First line of the chunk, 1-based. */
    public int getStartLine() {
        return startLine;
    }

    /** Last line of the chunk, 1-based and inclusive. */
    public int getEndLine() {
        return endLine;
    }

    /** Class, method or heading the chunk belongs to; may be null. */
    public String getSymbol() {
        return symbol;
    }

    public VectorEmbedding getEmbedding() {
        return embedding;
    }

    public String getEmbeddingContent() {
        return embeddingContent;
    }

    public void setEmbedding(VectorEmbedding embedding) {
        this.embedding = embedding;
    }

    public void setEmbeddingContent(String embeddingContent) {
        this.embeddingContent = embeddingContent;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String id;
        private UUID workspaceId;
        private SourceFile sourceFile;
        private String content;
        private int chunkIndex;
        private int startLine;
        private int endLine;
        private String symbol;
        private VectorEmbedding embedding;
        private String embeddingContent;

        private Builder() {}

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder workspaceId(UUID workspaceId) {
            this.workspaceId = workspaceId;
            return this;
        }

        public Builder sourceFile(SourceFile sourceFile) {
            this.sourceFile = sourceFile;
            return this;
        }

        public Builder content(String content) {
            this.content = content;
            return this;
        }

        public Builder chunkIndex(int chunkIndex) {
            this.chunkIndex = chunkIndex;
            return this;
        }

        public Builder startLine(int startLine) {
            this.startLine = startLine;
            return this;
        }

        public Builder endLine(int endLine) {
            this.endLine = endLine;
            return this;
        }

        public Builder symbol(String symbol) {
            this.symbol = symbol;
            return this;
        }

        public Builder embedding(VectorEmbedding embedding) {
            this.embedding = embedding;
            return this;
        }

        public Builder embeddingContent(String embeddingContent) {
            this.embeddingContent = embeddingContent;
            return this;
        }

        public CodeChunk build() {
            return new CodeChunk(this);
        }
    }
}
