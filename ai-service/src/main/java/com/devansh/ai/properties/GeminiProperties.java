package com.devansh.ai.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gemini")
public class GeminiProperties {

    private String apiKey;

    private String embeddingModel;

    private String chatModel;

    /**
     * Gemini task type for query embeddings, e.g. RETRIEVAL_QUERY. Leave
     * empty to send none. Pairs with the worker's document task type.
     */
    private String queryTaskType;

    public String getQueryTaskType() {
        return queryTaskType;
    }

    public void setQueryTaskType(String queryTaskType) {
        this.queryTaskType = queryTaskType;
    }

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

    public String getChatModel() {
        return chatModel;
    }

    public void setChatModel(String chatModel) {
        this.chatModel = chatModel;
    }

}
