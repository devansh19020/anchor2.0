package com.devansh.repo.service;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devansh.repo.dto.RepositoryIndexingStatusResponse;
import com.devansh.repo.event.IndexingStatusEvent;
import com.devansh.repo.model.IndexingStatus;
import com.devansh.repo.model.Repository;
import com.devansh.repo.repository.RepositoryRepository;

/**
 * Indexing status lives in Postgres. The worker reports progress through
 * Kafka status events, applied here; the API reads the stored value.
 */
@Service
public class RepositoryStatusService {

    private static final Logger log =
            LoggerFactory.getLogger(RepositoryStatusService.class);

    private final RepositoryRepository repositoryRepository;
    private final RepositoryAccess repositoryAccess;

    public RepositoryStatusService(
            RepositoryRepository repositoryRepository,
            RepositoryAccess repositoryAccess) {
        this.repositoryRepository = repositoryRepository;
        this.repositoryAccess = repositoryAccess;
    }

    @Transactional(readOnly = true)
    public RepositoryIndexingStatusResponse getStatus(UUID repositoryId, UUID userId) {

        Repository repository = repositoryAccess.findOwned(repositoryId, userId);

        return new RepositoryIndexingStatusResponse(
                repository.getId(),
                repository.getIndexingStatus().name(),
                repository.getStatusMessage(),
                repository.getStatusUpdatedAt()
        );
    }

    /**
     * Stores a status reported by the worker. Updates from an older indexing
     * run, out-of-order updates and updates for deleted repositories are
     * ignored.
     */
    @Transactional
    public void applyWorkerStatus(IndexingStatusEvent event) {

        IndexingStatus status;

        try {
            status = IndexingStatus.valueOf(event.status());
        } catch (IllegalArgumentException | NullPointerException e) {
            log.warn("Ignoring status event with unknown status: {}", event);
            return;
        }

        int updated = repositoryRepository.applyWorkerStatus(
                event.repositoryId(),
                event.generation(),
                status,
                truncate(event.message()),
                event.updatedAt() == null ? Instant.now() : event.updatedAt()
        );

        if (updated == 0) {
            log.debug("Ignored stale status {} for repository {} (generation {})",
                    status, event.repositoryId(), event.generation());
        }
    }

    private static String truncate(String message) {
        return message == null || message.length() <= 1000
                ? message
                : message.substring(0, 1000);
    }
}
