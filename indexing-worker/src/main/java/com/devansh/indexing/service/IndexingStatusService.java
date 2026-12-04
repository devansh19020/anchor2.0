package com.devansh.indexing.service;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.devansh.indexing.event.IndexingStatusEvent;
import com.devansh.indexing.event.RepositoryEvent;
import com.devansh.indexing.model.IndexingStatus;
import com.devansh.indexing.properties.IndexingProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Reports indexing progress. Every update is published to the status topic,
 * which repo-service stores in Postgres (the source of truth for status).
 *
 * <p>The last update per repository is also kept in Redis. The worker uses
 * it only to recognise work it already finished: if Kafka redelivers an
 * event after the job completed but before the offset was committed, the
 * job is skipped instead of run again.
 */
@Service
public class IndexingStatusService {

    private static final Logger log =
            LoggerFactory.getLogger(IndexingStatusService.class);

    private static final String KEY_PREFIX = "anchor:indexing:";

    private static final long SEND_TIMEOUT_SECONDS = 10;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final IndexingProperties properties;

    public IndexingStatusService(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            KafkaTemplate<String, Object> kafkaTemplate,
            IndexingProperties properties) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    /**
     * Publishes a status update and waits for Kafka to acknowledge it, so a
     * READY that cannot be delivered fails the job (and it is retried)
     * rather than being lost.
     */
    public void publish(
            RepositoryEvent event,
            IndexingStatus status,
            String message) {

        IndexingStatusEvent update = new IndexingStatusEvent(
                event.repositoryId(),
                event.generation(),
                status,
                message,
                Instant.now()
        );

        cache(update);

        try {
            kafkaTemplate.send(
                    properties.getTopics().getIndexingStatus(),
                    event.repositoryId().toString(),
                    update
            ).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted publishing status", e);

        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException(
                    "Could not publish indexing status for repository "
                            + event.repositoryId(), e);
        }
    }

    /**
     * True if this event needs no work: the same or a newer generation of
     * the repository already finished indexing.
     */
    public boolean isAlreadyIndexed(RepositoryEvent event) {

        IndexingStatusEvent last = lastUpdate(event.repositoryId());

        if (last == null) {
            return false;
        }

        if (last.generation() > event.generation()) {
            return true;
        }

        return last.generation() == event.generation()
                && last.status() == IndexingStatus.READY;
    }

    public void forget(UUID repositoryId) {
        redisTemplate.delete(KEY_PREFIX + repositoryId);
    }

    private void cache(IndexingStatusEvent update) {
        try {
            redisTemplate.opsForValue().set(
                    KEY_PREFIX + update.repositoryId(),
                    objectMapper.writeValueAsString(update),
                    7,
                    TimeUnit.DAYS
            );
        } catch (JsonProcessingException | RuntimeException e) {
            // The cache only short-cuts redeliveries; losing it is harmless
            log.warn("Could not cache status for {}: {}",
                    update.repositoryId(), e.toString());
        }
    }

    private IndexingStatusEvent lastUpdate(UUID repositoryId) {
        try {
            String json = redisTemplate.opsForValue().get(KEY_PREFIX + repositoryId);

            return json == null
                    ? null
                    : objectMapper.readValue(json, IndexingStatusEvent.class);

        } catch (JsonProcessingException | RuntimeException e) {
            log.warn("Could not read cached status for {}: {}",
                    repositoryId, e.toString());
            return null;
        }
    }
}
