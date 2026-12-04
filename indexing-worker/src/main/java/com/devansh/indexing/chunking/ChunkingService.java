package com.devansh.indexing.chunking;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.devansh.indexing.model.CodeChunk;
import com.devansh.indexing.model.IndexingContext;
import com.devansh.indexing.model.SourceDocument;
import com.devansh.indexing.model.SourceFile;
import com.devansh.indexing.properties.IndexingProperties;

/**
 * Picks a chunking strategy per file by language and turns the resulting
 * line ranges into chunks with deterministic ids.
 */
@Service
public class ChunkingService {

    private final List<ChunkingStrategy> languageStrategies;
    private final LineAwareChunkingStrategy defaultStrategy;
    private final IndexingProperties indexingProperties;

    public ChunkingService(
            JavaAstChunkingStrategy javaStrategy,
            MarkdownHeadingChunkingStrategy markdownStrategy,
            LineAwareChunkingStrategy defaultStrategy,
            IndexingProperties indexingProperties
    ) {
        this.languageStrategies = List.of(javaStrategy, markdownStrategy);
        this.defaultStrategy = defaultStrategy;
        this.indexingProperties = indexingProperties;
    }

    public IndexingContext chunkDocuments(IndexingContext context) {

        List<CodeChunk> chunks = new ArrayList<>();

        for (SourceDocument document : context.getDocuments()) {
            chunks.addAll(chunk(document));
        }

        context.setChunks(chunks);
        return context;
    }

    List<CodeChunk> chunk(SourceDocument document) {

        SourceFile file = document.getSourceFile();

        ChunkingStrategy strategy = languageStrategies.stream()
                .filter(candidate -> candidate.supports(file.getLanguage()))
                .findFirst()
                .orElse(defaultStrategy);

        List<ChunkSpan> spans = strategy.split(document);
        List<CodeChunk> chunks = new ArrayList<>(spans.size());

        for (int index = 0; index < spans.size(); index++) {

            ChunkSpan span = spans.get(index);

            chunks.add(CodeChunk.builder()
                    .id(ChunkIds.of(
                            file.getWorkspaceId(),
                            file.getPath(),
                            index,
                            indexingProperties.getIndexVersion()))
                    .workspaceId(file.getWorkspaceId())
                    .sourceFile(file)
                    .content(span.content())
                    .chunkIndex(index)
                    .startLine(span.startLine())
                    .endLine(span.endLine())
                    .symbol(span.symbol())
                    .build());
        }

        return chunks;
    }
}
