package com.devansh.indexing.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gemini")
public class GeminiProperties {

    private String apiKey;

    private String embeddingModel;


    /**
     * Gemini task type for document embeddings, e.g. RETRIEVAL_DOCUMENT.
     * Leave empty to send none. Must pair with ai-service's query task type.
     */
    private String documentTaskType;

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public void setEmbeddingModel(String embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public String getDocumentTaskType() {
        return documentTaskType;
    }

    public void setDocumentTaskType(String documentTaskType) {
        this.documentTaskType = documentTaskType;
    }


}
