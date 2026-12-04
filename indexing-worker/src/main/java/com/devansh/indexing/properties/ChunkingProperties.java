package com.devansh.indexing.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "chunking")
public class ChunkingProperties {

    /** Target maximum characters per chunk. */
    private int chunkSize = 1500;

    /** Characters of trailing context repeated at the start of the next line window. */
    private int overlap = 200;

    /**
     * A single method or constructor up to this size stays in one chunk even
     * when it exceeds chunkSize; larger ones are split into line windows.
     */
    private int maxSymbolSize = 4000;

    public int getChunkSize() {
        return chunkSize;
    }

    public void setChunkSize(int chunkSize) {
        this.chunkSize = chunkSize;
    }

    public int getOverlap() {
        return overlap;
    }

    public void setOverlap(int overlap) {
        this.overlap = overlap;
    }

    public int getMaxSymbolSize() {
        return maxSymbolSize;
    }

    public void setMaxSymbolSize(int maxSymbolSize) {
        this.maxSymbolSize = maxSymbolSize;
    }

    /** Fails fast on settings that would loop forever or make no sense. */
    public void validate() {
        if (chunkSize <= 0 || overlap < 0 || overlap >= chunkSize
                || maxSymbolSize < chunkSize) {
            throw new IllegalStateException(
                    "Invalid chunking config: need chunk-size > 0, "
                            + "0 <= overlap < chunk-size and "
                            + "max-symbol-size >= chunk-size (got chunk-size="
                            + chunkSize + ", overlap=" + overlap
                            + ", max-symbol-size=" + maxSymbolSize + ")");
        }
    }
}
