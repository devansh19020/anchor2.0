package com.devansh.indexing.dto.chroma;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Body of Chroma's create-collection call. The configuration selects the
 * HNSW distance function; ANCHOR uses cosine.
 */
public record CreateCollectionRequest(
        String name,
        @JsonProperty("get_or_create") boolean getOrCreate,
        Map<String, Object> configuration
) {

    public static CreateCollectionRequest cosine(String name) {
        return new CreateCollectionRequest(
                name,
                true,
                Map.of("hnsw", Map.of("space", "cosine"))
        );
    }
}
