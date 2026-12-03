package com.devansh.ai.vectorstore;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import com.devansh.ai.dto.chroma.CreateCollectionResponse;
import com.devansh.ai.properties.ChromaProperties;

/**
 * Resolves the Chroma collection id lazily. The indexing worker creates the
 * collection, so it may not exist yet when ai-service starts; resolving on
 * first use lets ai-service start in any order.
 */
@Component
public class CollectionManager {

    private static final Logger log =
        LoggerFactory.getLogger(CollectionManager.class);

    private final ChromaClient chromaClient;

    private final ChromaProperties properties;

    private volatile String collectionId;

    public CollectionManager(
            ChromaClient chromaClient,
            ChromaProperties properties
    ) {
        this.chromaClient = chromaClient;
        this.properties = properties;
    }

    /**
     * Returns the collection id, or empty if the collection does not exist
     * yet (nothing has been indexed).
     */
    public Optional<String> getCollectionId() {

        String cached = collectionId;

        if (cached != null) {
            return Optional.of(cached);
        }

        String name = properties.getCollection().getName();

        try {
            CreateCollectionResponse response =
                    chromaClient.getCollection(name);

            collectionId = response.getId();

            log.info(
                    "Chroma collection resolved: {} ({})",
                    name,
                    collectionId
            );

            return Optional.of(collectionId);

        } catch (HttpClientErrorException.NotFound e) {

            log.warn("Chroma collection {} does not exist yet", name);

            return Optional.empty();
        }
    }

    /**
     * Forgets the cached id, e.g. after the collection was recreated.
     */
    public void invalidate() {
        collectionId = null;
    }

}
