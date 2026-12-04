package com.devansh.repo.outbox;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.devansh.repo.model.OutboxEvent;
import com.devansh.repo.repository.OutboxEventRepository;

/**
 * Publishes outbox events to Kafka in creation order and marks them sent.
 *
 * <p>Delivery is at least once: if the process dies after Kafka accepted an
 * event but before the row is marked, the event is sent again. The worker
 * is idempotent, so a duplicate is harmless. When Kafka is unavailable the
 * batch stops at the first failure and is retried on the next run, so
 * events are never reordered.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private static final long SEND_TIMEOUT_SECONDS = 10;

    private static final Duration RETENTION = Duration.ofDays(7);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final int batchSize;

    public OutboxRelay(
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${outbox.relay.batch-size:50}") int batchSize) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${outbox.relay.interval-ms:1000}")
    @Transactional
    public void relay() {

        List<OutboxEvent> events = outboxEventRepository.lockUnpublished(batchSize);

        for (OutboxEvent event : events) {
            try {
                kafkaTemplate.send(event.getTopic(), event.getEventKey(), event.getPayload())
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);

                event.markPublished();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                event.markFailed("Interrupted");
                return;

            } catch (ExecutionException | TimeoutException | RuntimeException e) {
                event.markFailed(e.toString());

                log.warn("Outbox event {} not published (attempt {}): {}",
                        event.getId(), event.getAttempts(), e.toString());
                return;
            }
        }

        if (!events.isEmpty()) {
            log.debug("Relayed {} outbox events", events.size());
        }
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    @Transactional
    public void deleteOldPublishedEvents() {
        int deleted = outboxEventRepository.deletePublishedBefore(
                Instant.now().minus(RETENTION));

        if (deleted > 0) {
            log.info("Deleted {} published outbox events", deleted);
        }
    }
}
