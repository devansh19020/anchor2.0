package com.devansh.indexing.dto.chroma;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateCollectionResponse {

    private String id;
    private String name;

    @JsonProperty("configuration_json")
    private Map<String, Object> configuration;

    public CreateCollectionResponse() {
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Map<String, Object> getConfiguration() {
        return configuration;
    }

    /** The HNSW distance function, e.g. "cosine" or "l2"; null if unknown. */
    public String distanceSpace() {
        if (configuration == null
                || !(configuration.get("hnsw") instanceof Map<?, ?> hnsw)) {
            return null;
        }

        Object space = hnsw.get("space");
        return space == null ? null : space.toString();
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setConfiguration(Map<String, Object> configuration) {
        this.configuration = configuration;
    }
}
