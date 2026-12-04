package com.devansh.indexing.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.devansh.indexing.event.RepositoryEvent;
import com.devansh.indexing.event.RepositoryEventType;
import com.devansh.indexing.exception.NonRetryableIndexingException;
import com.devansh.indexing.service.RepositoryIndexingService;

@Component
public class RepositoryEventConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(RepositoryEventConsumer.class);

    private final RepositoryIndexingService indexingService;

    public RepositoryEventConsumer(RepositoryIndexingService indexingService) {
        this.indexingService = indexingService;
    }

    @KafkaListener(
            topics = "${indexing.topics.repository-events}",
            groupId = "anchor-indexing-worker"
    )
    public void consume(RepositoryEvent event) {

        validate(event);

        log.info("Received {} for repository {}",
                event.eventType(), event.repositoryId());

        switch (event.eventType()) {
            case INDEX_REQUESTED -> indexingService.indexRepository(event);
            case DELETE_REQUESTED -> indexingService.deleteRepository(event);
        }
    }

    private static void validate(RepositoryEvent event) {
        if (event == null
                || event.eventType() == null
                || event.repositoryId() == null
                || event.workspaceId() == null) {
            throw new NonRetryableIndexingException(
                    "Malformed repository event: " + event);
        }

        if (event.eventType() == RepositoryEventType.INDEX_REQUESTED
                && (event.owner() == null || event.repositoryName() == null
                    || event.defaultBranch() == null)) {
            throw new NonRetryableIndexingException(
                    "Index event without repository coordinates: " + event);
        }
    }
}
