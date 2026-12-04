package com.devansh.repo.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    // Events are keyed by repositoryId; partitions bound the worker's parallelism
    private static final int PARTITIONS = 3;

    @Bean
    public NewTopic repositoryEventsTopic(
            @Value("${repo.topics.repository-events}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).replicas(1).build();
    }

    @Bean
    public NewTopic indexingStatusTopic(
            @Value("${repo.topics.indexing-status}") String topic) {
        return TopicBuilder.name(topic).partitions(PARTITIONS).replicas(1).build();
    }

    /**
     * Status updates are retried briefly (the database may be restarting),
     * then logged and skipped: a later update for the same repository
     * supersedes a lost one. Malformed records are skipped immediately.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {
        return new DefaultErrorHandler(
                (record, failure) -> log.error(
                        "Skipping status record {}-{}@{}",
                        record.topic(), record.partition(), record.offset(), failure),
                new FixedBackOff(2_000, 3)
        );
    }
}
