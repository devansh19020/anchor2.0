package com.devansh.repo.consumer;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.devansh.repo.event.IndexingStatusEvent;
import com.devansh.repo.service.RepositoryStatusService;

@Component
public class IndexingStatusConsumer {

    private final RepositoryStatusService statusService;

    public IndexingStatusConsumer(RepositoryStatusService statusService) {
        this.statusService = statusService;
    }

    @KafkaListener(
            topics = "${repo.topics.indexing-status}",
            groupId = "anchor-repo-service"
    )
    public void consume(IndexingStatusEvent event) {
        statusService.applyWorkerStatus(event);
    }
}
