package com.devansh.indexing.vectorstore;

import java.util.List;

import org.springframework.stereotype.Component;

import com.devansh.indexing.dto.chroma.AddEmbeddingsRequest;
import com.devansh.indexing.model.CodeChunk;

@Component
public class ChromaVectorStore implements VectorStore {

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
    public void store(List<CodeChunk> chunks) {

        if (chunks == null || chunks.isEmpty()) {
            return;
        }

        // Chroma rejects requests larger than its max batch size,
        // so large repositories are written in several requests
        for (int start = 0; start < chunks.size(); start += BATCH_SIZE) {

            List<CodeChunk> batch = chunks.subList(
                    start,
                    Math.min(start + BATCH_SIZE, chunks.size())
            );

            MappedChromaDocuments mapped =
                    documentMapper.map(batch);

            AddEmbeddingsRequest request =
                    AddEmbeddingsRequest.builder()
                            .ids(mapped.getIds())
                            .documents(mapped.getDocuments())
                            .embeddings(mapped.getEmbeddings())
                            .metadatas(mapped.getMetadatas())
                            .build();

            chromaClient.add(
                    collectionManager.getCollectionId(),
                    request
            );
        }

    }

    @Override
    public int count() {

        return chromaClient.count(
                collectionManager.getCollectionId()
        );

    }

}