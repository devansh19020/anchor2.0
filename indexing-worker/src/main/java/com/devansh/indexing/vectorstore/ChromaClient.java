package com.devansh.indexing.vectorstore;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.devansh.indexing.dto.chroma.AddEmbeddingsRequest;
import com.devansh.indexing.dto.chroma.CreateCollectionRequest;
import com.devansh.indexing.dto.chroma.CreateCollectionResponse;
import com.devansh.indexing.dto.chroma.DeleteRecordsRequest;
import com.devansh.indexing.properties.ChromaProperties;
import com.devansh.indexing.util.ChromaConstants;

/** Thin client for the Chroma v2 REST API. */
@Component
public class ChromaClient {

    private static final String COLLECTIONS =
            "/api/v2/tenants/{tenant}/databases/{database}/collections";

    private final RestClient restClient;

    public ChromaClient(
            RestClient.Builder builder,
            ChromaProperties properties
    ) {
        this.restClient = builder
                .baseUrl("http://" + properties.getHost() + ":" + properties.getPort())
                .build();
    }

    /** Gets the collection, creating it with cosine distance if missing. */
    public CreateCollectionResponse getOrCreateCollection(String collectionName) {
        return restClient.post()
                .uri(COLLECTIONS,
                        ChromaConstants.DEFAULT_TENANT,
                        ChromaConstants.DEFAULT_DATABASE)
                .body(CreateCollectionRequest.cosine(collectionName))
                .retrieve()
                .body(CreateCollectionResponse.class);
    }

    /** Inserts records, replacing any with the same id. */
    public void upsert(String collectionId, AddEmbeddingsRequest request) {
        restClient.post()
                .uri(COLLECTIONS + "/{collectionId}/upsert",
                        ChromaConstants.DEFAULT_TENANT,
                        ChromaConstants.DEFAULT_DATABASE,
                        collectionId)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

    /** Deletes every record whose metadata matches the where filter. */
    public void delete(String collectionId, DeleteRecordsRequest request) {
        restClient.post()
                .uri(COLLECTIONS + "/{collectionId}/delete",
                        ChromaConstants.DEFAULT_TENANT,
                        ChromaConstants.DEFAULT_DATABASE,
                        collectionId)
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

}
