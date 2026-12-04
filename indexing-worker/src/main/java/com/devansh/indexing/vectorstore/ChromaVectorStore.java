package com.devansh.indexing.vectorstore;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.devansh.indexing.dto.chroma.AddEmbeddingsRequest;
import com.devansh.indexing.dto.chroma.DeleteRecordsRequest;
import com.devansh.indexing.model.CodeChunk;

@Component
public class ChromaVectorStore implements VectorStore {

    // Chroma rejects requests larger than its max batch size
    private static final int BATCH_SIZE = 500;

    private final ChromaClient chromaClient;

    private final ChromaDocumentMapper documentMapper;

    private final CollectionManager collectionManager;

    public ChromaVectorStore(
            ChromaClient chromaClient,
            ChromaDocumentMapper documentMapper,
            CollectionManager collectionManager
    ) {
        this.chromaClient = chromaClient;
        this.documentMapper = documentMapper;
        this.collectionManager = collectionManager;
    }

    @Override
    public void replaceWorkspace(
            UUID workspaceId,
            String runId,
            List<CodeChunk> chunks
    ) {
        String collectionId = collectionManager.getCollectionId();

        for (int start = 0; start < chunks.size(); start += BATCH_SIZE) {

            List<CodeChunk> batch = chunks.subList(
                    start, Math.min(start + BATCH_SIZE, chunks.size()));

            MappedChromaDocuments mapped = documentMapper.map(batch, runId);

            chromaClient.upsert(collectionId, AddEmbeddingsRequest.builder()
                    .ids(mapped.getIds())
                    .documents(mapped.getDocuments())
                    .embeddings(mapped.getEmbeddings())
                    .metadatas(mapped.getMetadatas())
                    .build());
        }

        // Remove vectors left by earlier runs: deleted files, files that
        // now produce fewer chunks, and the previous index version
        chromaClient.delete(collectionId, new DeleteRecordsRequest(Map.of(
                "$and", List.of(
                        Map.of(ChromaDocumentMapper.WORKSPACE_ID, workspaceId.toString()),
                        Map.of(ChromaDocumentMapper.INDEX_RUN, Map.of("$ne", runId))
                ))));
    }

    @Override
    public void deleteWorkspace(UUID workspaceId) {
        chromaClient.delete(
                collectionManager.getCollectionId(),
                new DeleteRecordsRequest(Map.of(
                        ChromaDocumentMapper.WORKSPACE_ID, workspaceId.toString())));
    }

}
