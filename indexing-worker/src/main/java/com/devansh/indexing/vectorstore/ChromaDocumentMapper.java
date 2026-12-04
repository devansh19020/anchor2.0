package com.devansh.indexing.vectorstore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.devansh.indexing.model.CodeChunk;
import com.devansh.indexing.model.SourceFile;
import com.devansh.indexing.properties.IndexingProperties;

/**
 * Maps chunks to Chroma records. The metadata keys are a contract with
 * ai-service (QueryResultMapper), which filters and builds sources from them.
 */
@Component
public class ChromaDocumentMapper {

    public static final String WORKSPACE_ID = "workspaceId";
    public static final String INDEX_RUN = "indexRun";

    private final IndexingProperties indexingProperties;

    public ChromaDocumentMapper(IndexingProperties indexingProperties) {
        this.indexingProperties = indexingProperties;
    }

    public MappedChromaDocuments map(List<CodeChunk> chunks, String runId) {

        List<String> ids = new ArrayList<>();
        List<String> documents = new ArrayList<>();
        List<float[]> embeddings = new ArrayList<>();
        List<Map<String, Object>> metadatas = new ArrayList<>();

        for (CodeChunk chunk : chunks) {
            ids.add(chunk.getId());
            documents.add(chunk.getContent());
            embeddings.add(chunk.getEmbedding().getVector());
            metadatas.add(createMetadata(chunk, runId));
        }

        return MappedChromaDocuments.builder()
                .ids(ids)
                .documents(documents)
                .embeddings(embeddings)
                .metadatas(metadatas)
                .build();
    }

    private Map<String, Object> createMetadata(CodeChunk chunk, String runId) {

        SourceFile file = chunk.getSourceFile();

        Map<String, Object> metadata = new HashMap<>();

        metadata.put(WORKSPACE_ID, chunk.getWorkspaceId().toString());
        metadata.put(INDEX_RUN, runId);
        metadata.put("chunkId", chunk.getId());
        metadata.put("chunkIndex", chunk.getChunkIndex());

        metadata.put("path", file.getPath());
        metadata.put("fileName", file.getFileName());
        metadata.put("language", file.getLanguage().name());
        metadata.put("startLine", chunk.getStartLine());
        metadata.put("endLine", chunk.getEndLine());

        putIfPresent(metadata, "symbol", chunk.getSymbol());
        putIfPresent(metadata, "packageName", file.getPackageName());
        putIfPresent(metadata, "className", file.getClassName());

        metadata.put("indexVersion", indexingProperties.getIndexVersion());
        metadata.put("embeddingModel", chunk.getEmbedding().getModel());

        return metadata;
    }

    private static void putIfPresent(
            Map<String, Object> metadata,
            String key,
            String value
    ) {
        if (value != null && !value.isBlank()) {
            metadata.put(key, value);
        }
    }

}
