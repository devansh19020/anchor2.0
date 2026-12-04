package com.devansh.indexing.embedding;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.devansh.indexing.model.CodeChunk;
import com.devansh.indexing.model.IndexingContext;

import dev.langchain4j.exception.RateLimitException;

@Service
public class EmbeddingService {

    private static final Logger log =
            LoggerFactory.getLogger(EmbeddingService.class);

    // Gemini batchEmbedContents accepts at most 100 texts per request
    private static final int BATCH_SIZE = 100;

    // Backoff for sustained rate limiting (HTTP 429): 2s, 4s, 8s, 16s, 32s
    private static final int MAX_RATE_LIMIT_RETRIES = 5;
    private static final long INITIAL_BACKOFF_MS = 2_000;

    private final EmbeddingModel embeddingModel;
    private final EmbeddingContentBuilder contentBuilder;

    public EmbeddingService(
            EmbeddingModel embeddingModel,
            EmbeddingContentBuilder contentBuilder) {
        this.embeddingModel = embeddingModel;
        this.contentBuilder = contentBuilder;
    }

    public IndexingContext generateEmbeddings(IndexingContext context) {

        List<CodeChunk> chunks = context.getChunks();

        if (chunks.isEmpty()) {
            return context;
        }

        for (CodeChunk chunk : chunks) {
            chunk.setEmbeddingContent(contentBuilder.build(chunk));
        }

        for (int start = 0; start < chunks.size(); start += BATCH_SIZE) {

            int end = Math.min(start + BATCH_SIZE, chunks.size());

            embedWithBackoff(chunks.subList(start, end));

            log.info("Embedded {}/{} chunks", end, chunks.size());
        }

        return context;
    }

    private void embedWithBackoff(List<CodeChunk> batch) {

        long backoffMs = INITIAL_BACKOFF_MS;

        for (int attempt = 0; ; attempt++) {
            try {
                embeddingModel.embedAll(batch);
                return;
            } catch (RateLimitException e) {
                if (attempt >= MAX_RATE_LIMIT_RETRIES) {
                    throw e;
                }

                log.warn("Gemini rate limit hit, retrying in {} ms", backoffMs);
                sleep(backoffMs);
                backoffMs *= 2;
            }
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Interrupted while waiting to retry embeddings", e);
        }
    }
}
