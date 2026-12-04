package com.devansh.indexing.chunking;

import java.util.List;

import org.springframework.stereotype.Component;

import com.devansh.indexing.model.Language;
import com.devansh.indexing.model.SourceDocument;
import com.devansh.indexing.properties.ChunkingProperties;

/**
 * Default strategy for any language: windows of whole lines up to
 * chunk-size characters, with overlap.
 */
@Component
public class LineAwareChunkingStrategy implements ChunkingStrategy {

    private final ChunkingProperties properties;

    public LineAwareChunkingStrategy(ChunkingProperties properties) {
        properties.validate();
        this.properties = properties;
    }

    @Override
    public boolean supports(Language language) {
        return true;
    }

    @Override
    public List<ChunkSpan> split(SourceDocument document) {
        String[] lines = LineChunker.lines(document.getContent());

        return LineChunker.windows(
                lines,
                0,
                lines.length,
                null,
                properties.getChunkSize(),
                properties.getOverlap()
        );
    }
}
