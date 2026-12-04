package com.devansh.repo.outbox;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.devansh.repo.event.RepositoryEvent;
import com.devansh.repo.model.OutboxEvent;
import com.devansh.repo.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Queues events in the outbox table. Must run inside the transaction that
 * makes the change the event announces.
 */
@Service
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final String repositoryEventsTopic;

    public OutboxService(
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper,
            @Value("${repo.topics.repository-events}") String repositoryEventsTopic) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
        this.repositoryEventsTopic = repositoryEventsTopic;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(RepositoryEvent event) {
        try {
            outboxEventRepository.save(new OutboxEvent(
                    repositoryEventsTopic,
                    event.repositoryId().toString(),
                    objectMapper.writeValueAsString(event)
            ));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise " + event, e);
        }
    }
}
