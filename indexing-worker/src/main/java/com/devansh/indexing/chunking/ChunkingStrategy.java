package com.devansh.indexing.chunking;

import java.util.List;

import com.devansh.indexing.model.Language;
import com.devansh.indexing.model.SourceDocument;

public interface ChunkingStrategy {

    /** Whether this strategy understands files of the given language. */
    boolean supports(Language language);

    /** Cuts a document into chunks of whole lines. */
    List<ChunkSpan> split(SourceDocument document);

}
