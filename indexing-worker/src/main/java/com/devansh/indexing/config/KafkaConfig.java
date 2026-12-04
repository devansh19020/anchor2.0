package com.devansh.indexing.config;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.kafka.DefaultKafkaProducerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.util.backoff.ExponentialBackOff;

import com.devansh.indexing.event.RepositoryEvent;
import com.devansh.indexing.event.RepositoryEventType;
import com.devansh.indexing.exception.NonRetryableIndexingException;
import com.devansh.indexing.model.IndexingStatus;
import com.devansh.indexing.properties.IndexingProperties;
import com.devansh.indexing.service.FailureReasons;
import com.devansh.indexing.service.IndexingStatusService;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Kafka failure handling for the worker:
 * <ul>
 *   <li>Malformed records fail in ErrorHandlingDeserializer (configured in
 *       application.properties) and go straight to the dead-letter topic
 *       instead of blocking the partition forever.</li>
 *   <li>Other failures are retried with exponential backoff. Failures that
 *       cannot succeed on retry are not retried.</li>
 *   <li>When retries run out, the repository is marked FAILED and the record
 *       is published to {@code <topic>.DLT} for inspection or replay.</li>
 * </ul>
 */
@Configuration
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    private static final int PARTITIONS = 3;

    /**
     * Customises Boot's producer factory (which already carries the
     * connection settings): keys are strings, status events are JSON without
     * type headers, and records sent to the DLT keep their original value,
     * either the event object or the raw bytes of a record that could not be
     * deserialized.
     */
    @Bean
    @SuppressWarnings({"unchecked", "rawtypes"})
    public DefaultKafkaProducerFactoryCustomizer producerSerializers(ObjectMapper objectMapper) {

        // Boot's ObjectMapper writes Instants as ISO-8601 strings, matching
        // contracts/indexing-status-event.json
        JsonSerializer<Object> json = new JsonSerializer<>(objectMapper);
        json.setAddTypeInfo(false);

        Map<Class<?>, Serializer<?>> delegates = new LinkedHashMap<>();
        delegates.put(byte[].class, new ByteArraySerializer());
        delegates.put(Object.class, json);

        return factory -> {
            ((DefaultKafkaProducerFactory) factory).setKeySerializer(new StringSerializer());
            ((DefaultKafkaProducerFactory) factory).setValueSerializer(
                    new DelegatingByTypeSerializer(delegates, true));
        };
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(
            KafkaTemplate<String, Object> kafkaTemplate,
            IndexingStatusService statusService,
            @Value("${indexing.retry.max-retries:2}") int maxRetries,
            @Value("${indexing.retry.initial-interval:10s}") Duration initialInterval) {

        // Explicit destination: the library default suffix changed between
        // Spring Kafka versions (.DLT, then -dlt). Same partition as the
        // source record, so per-repository order is kept.
        DeadLetterPublishingRecoverer deadLetter = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, failure) -> new TopicPartition(
                        deadLetterTopic(record.topic()), record.partition()));

        ExponentialBackOff backOff = new ExponentialBackOffWithMaxRetries(maxRetries);
        backOff.setInitialInterval(initialInterval.toMillis());
        backOff.setMultiplier(3);
        backOff.setMaxInterval(initialInterval.toMillis() * 9);

        DefaultErrorHandler handler = new DefaultErrorHandler(
                (record, failure) -> {
                    markFailed(statusService, record, failure);
                    deadLetter.accept(record, failure);
                },
                backOff
        );

        handler.addNotRetryableExceptions(
                NonRetryableIndexingException.class,
                IllegalArgumentException.class
        );

        return handler;
    }

    static String deadLetterTopic(String topic) {
        return topic + ".DLT";
    }

    private static void markFailed(
            IndexingStatusService statusService,
            ConsumerRecord<?, ?> record,
            Exception failure) {

        log.error("Giving up on record {}-{}@{}, sending it to the DLT",
                record.topic(), record.partition(), record.offset(), failure);

        if (!(record.value() instanceof RepositoryEvent event)
                || event.eventType() != RepositoryEventType.INDEX_REQUESTED
                || event.repositoryId() == null) {
            return;
        }

        try {
            statusService.publish(event, IndexingStatus.FAILED, FailureReasons.of(failure));
        } catch (RuntimeException e) {
            // Still dead-letter the record; the status stays as last reported
            log.error("Could not publish FAILED for repository {}",
                    event.repositoryId(), e);
        }
    }

    @Bean
    public NewTopic repositoryEventsTopic(IndexingProperties properties) {
        return TopicBuilder.name(properties.getTopics().getRepositoryEvents())
                .partitions(PARTITIONS).replicas(1).build();
    }

    /** The DLT needs as many partitions as its source topic. */
    @Bean
    public NewTopic repositoryEventsDeadLetterTopic(IndexingProperties properties) {
        return TopicBuilder.name(deadLetterTopic(properties.getTopics().getRepositoryEvents()))
                .partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    public NewTopic indexingStatusTopic(IndexingProperties properties) {
        return TopicBuilder.name(properties.getTopics().getIndexingStatus())
                .partitions(PARTITIONS).replicas(1).build();
    }
}
