package com.devansh.indexing.embedding;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Component;

import com.devansh.indexing.model.CodeChunk;
import com.devansh.indexing.model.VectorEmbedding;
import com.devansh.indexing.properties.GeminiProperties;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.googleai.GoogleAiEmbeddingModel;

@Component
public class GeminiEmbeddingModel implements EmbeddingModel {

    private final GoogleAiEmbeddingModel embeddingModel;

    private final GeminiProperties properties;

    public GeminiEmbeddingModel(
            GoogleAiEmbeddingModel embeddingModel,
            GeminiProperties properties
    ) {

        this.embeddingModel = embeddingModel;
        this.properties = properties;

    }

    @Override
    public void embedAll(List<CodeChunk> chunks) {

        if (chunks.isEmpty()) {
            return;
        }

        List<TextSegment> segments = chunks.stream()
                .map(chunk -> TextSegment.from(chunk.getEmbeddingContent()))
                .toList();

        List<Embedding> embeddings =
                embeddingModel.embedAll(segments).content();

        if (embeddings == null || embeddings.size() != chunks.size()) {
            throw new IllegalStateException(
                    "Gemini returned "
                            + (embeddings == null ? 0 : embeddings.size())
                            + " embeddings for " + chunks.size() + " chunks");
        }

        Instant now = Instant.now();

        for (int i = 0; i < chunks.size(); i++) {

            float[] vector = embeddings.get(i).vector();

            chunks.get(i).setEmbedding(
                    VectorEmbedding.builder()
                            .vector(vector)
                            .dimensions(vector.length)
                            .model(properties.getEmbeddingModel())
                            .createdAt(now)
                            .build()
            );
        }

    }

}
