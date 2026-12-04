package com.devansh.indexing.vectorstore;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.devansh.indexing.dto.chroma.CreateCollectionResponse;
import com.devansh.indexing.properties.ChromaProperties;

import jakarta.annotation.PostConstruct;

/**
 * Creates the Chroma collection at startup (cosine distance) and refuses to
 * run against an existing collection that uses another distance function:
 * ai-service converts distances to scores assuming cosine.
 */
@Component
public class CollectionManager {

    private static final Logger log =
            LoggerFactory.getLogger(CollectionManager.class);

    private static final String REQUIRED_SPACE = "cosine";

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

    @PostConstruct
    public void initialize() {

        String name = properties.getCollection().getName();

        CreateCollectionResponse response =
                chromaClient.getOrCreateCollection(name);

        String space = response.distanceSpace();

        if (space != null && !REQUIRED_SPACE.equals(space)) {
            throw new IllegalStateException(
                    "Chroma collection '" + name + "' uses '" + space
                            + "' distance but ANCHOR needs cosine. Set "
                            + "CHROMA_COLLECTION_NAME to a new name (the default "
                            + "is anchor-codebase-v2) and re-index.");
        }

        this.collectionId = response.getId();

        log.info("Chroma collection ready: {} ({}, {} distance)",
                name, collectionId, space);
    }

    public String getCollectionId() {
        return collectionId;
    }

}
