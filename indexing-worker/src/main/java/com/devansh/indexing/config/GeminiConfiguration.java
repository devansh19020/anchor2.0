package com.devansh.indexing.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.devansh.indexing.properties.GeminiProperties;

import dev.langchain4j.model.googleai.GoogleAiEmbeddingModel;

@Configuration
public class GeminiConfiguration {

    private final GeminiProperties properties;

    public GeminiConfiguration(GeminiProperties properties) {
        this.properties = properties;
    }

    @Bean
    public GoogleAiEmbeddingModel embeddingModel() {

        GoogleAiEmbeddingModel.GoogleAiEmbeddingModelBuilder builder =
                GoogleAiEmbeddingModel.builder()
                        .apiKey(properties.getApiKey())
                        .modelName(properties.getEmbeddingModel());

        // Documents and queries use asymmetric task types, so a question
        // and the code that answers it land close together
        String taskType = properties.getDocumentTaskType();

        if (taskType != null && !taskType.isBlank()) {
            builder.taskType(
                    GoogleAiEmbeddingModel.TaskType.valueOf(taskType.trim()));
        }

        return builder.build();
    }

}
