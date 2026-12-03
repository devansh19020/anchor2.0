package com.devansh.ai.vectorstore;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import com.devansh.ai.dto.chroma.QueryRequest;
import com.devansh.ai.dto.chroma.QueryResponse;
import com.devansh.ai.model.RetrievedChunk;
import com.devansh.ai.util.ChromaConstants;

@Component
public class ChromaVectorStore implements VectorStore {

    private final ChromaClient chromaClient;

    private final CollectionManager collectionManager;

    private final QueryResultMapper mapper;

    public ChromaVectorStore(
            ChromaClient chromaClient,
            QueryResultMapper mapper,
            CollectionManager collectionManager
    ) {

        this.chromaClient = chromaClient;
        this.mapper = mapper;
        this.collectionManager = collectionManager;

    }

        @Override
        public List<RetrievedChunk> search(
                String workspaceId,
                float[] queryEmbedding,
                int topK
        ) {

        QueryRequest request =
                QueryRequest.from(
                        workspaceId,
                        queryEmbedding,
                        topK,
                        ChromaConstants.QUERY_INCLUDE
                );

        Optional<String> collectionId =
                collectionManager.getCollectionId();

        // No collection yet means nothing has been indexed
        if (collectionId.isEmpty()) {
            return List.of();
        }

        QueryResponse response;

        try {
            response = chromaClient.query(collectionId.get(), request);

        } catch (HttpClientErrorException.NotFound e) {

            // The collection was deleted or recreated since the id was
            // cached: resolve it again and retry once
            collectionManager.invalidate();
            collectionId = collectionManager.getCollectionId();

            if (collectionId.isEmpty()) {
                return List.of();
            }

            response = chromaClient.query(collectionId.get(), request);
        }

        return mapper.map(response);
        }

}