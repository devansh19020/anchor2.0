package com.devansh.repo.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.devansh.repo.dto.GithubRepositoryResponse;
import com.devansh.repo.dto.RepositoryImportRequest;
import com.devansh.repo.dto.RepositoryResponse;
import com.devansh.repo.event.RepositoryEvent;
import com.devansh.repo.event.RepositoryEventType;
import com.devansh.repo.exception.RepositoryConflictException;
import com.devansh.repo.github.GithubClient;
import com.devansh.repo.github.GithubUrlValidator;
import com.devansh.repo.github.GithubUrlValidator.GithubRepositoryInfo;
import com.devansh.repo.model.IndexingStatus;
import com.devansh.repo.model.Repository;
import com.devansh.repo.outbox.OutboxService;
import com.devansh.repo.repository.RepositoryRepository;

@Service
public class RepositoryService {

    /**
     * A repository still IMPORTING/INDEXING after this long is assumed stuck
     * (e.g. its event was lost before the outbox existed) and may be re-indexed.
     */
    static final Duration STALE_INDEXING_AFTER = Duration.ofMinutes(30);

    private final RepositoryRepository repositoryRepository;
    private final GithubUrlValidator githubUrlValidator;
    private final GithubClient githubClient;
    private final OutboxService outboxService;
    private final RepositoryAccess repositoryAccess;
    private final TransactionTemplate transactionTemplate;

    public RepositoryService(
            RepositoryRepository repositoryRepository,
            GithubUrlValidator githubUrlValidator,
            GithubClient githubClient,
            OutboxService outboxService,
            RepositoryAccess repositoryAccess,
            TransactionTemplate transactionTemplate
    ) {
        this.repositoryRepository = repositoryRepository;
        this.githubUrlValidator = githubUrlValidator;
        this.githubClient = githubClient;
        this.outboxService = outboxService;
        this.repositoryAccess = repositoryAccess;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Saves the repository and queues its indexing event in one transaction,
     * so a saved repository always gets indexed (or the import fails as a
     * whole). The GitHub lookup happens before the transaction so no database
     * connection is held during the HTTP call.
     */
    public RepositoryResponse importRepository(
            UUID userId,
            RepositoryImportRequest request
    ) {
        GithubRepositoryInfo githubInfo =
                githubUrlValidator.parse(request.getRepositoryUrl());

        // Cheap check before calling GitHub; the unique constraint is the real guard
        ensureNotImported(userId, keyOf(githubInfo.owner(), githubInfo.repositoryName()));

        GithubRepositoryResponse github = githubClient.fetchRepository(
                githubInfo.owner(),
                githubInfo.repositoryName()
        );

        /*
         * Only public repositories are supported. The server's GitHub token
         * may see private repositories, which other users must not access.
         */
        if (github == null || github.isPrivateRepository()) {
            throw new IllegalArgumentException(
                    "Only public GitHub repositories can be imported");
        }

        // GitHub's canonical owner/name: follows renames and fixes casing
        String fullName = github.getFullName() != null
                ? github.getFullName()
                : githubInfo.owner() + "/" + github.getName();

        String owner = fullName.substring(0, fullName.indexOf('/'));
        String repositoryKey = fullName.toLowerCase(Locale.ROOT);

        ensureNotImported(userId, repositoryKey);

        try {
            return transactionTemplate.execute(status -> {

                Repository repository = new Repository();
                repository.setUserId(userId);
                repository.setWorkspaceId(UUID.randomUUID());
                repository.setRepositoryUrl("https://github.com/" + fullName);
                repository.setRepositoryKey(repositoryKey);
                repository.setOwner(owner);
                repository.setRepositoryName(github.getName());
                repository.setDescription(truncate(github.getDescription(), 1000));
                repository.setDefaultBranch(github.getDefaultBranch());
                repository.setLanguage(github.getLanguage());
                repository.setPrivateRepository(false);
                repository.setIndexGeneration(1);
                repository.markStatus(IndexingStatus.IMPORTING, "Queued for indexing");

                Repository saved = repositoryRepository.saveAndFlush(repository);

                outboxService.enqueue(
                        RepositoryEvent.of(RepositoryEventType.INDEX_REQUESTED, saved));

                return RepositoryResponse.from(saved);
            });

        } catch (DataIntegrityViolationException e) {
            // Another request imported the same repository concurrently
            throw new RepositoryConflictException("Repository already imported");
        }
    }

    /**
     * Queues a fresh indexing run. Status events from the previous run are
     * ignored from now on because the generation changes.
     */
    @Transactional
    public RepositoryResponse reindex(UUID userId, UUID repositoryId) {

        Repository repository = repositoryAccess.findOwned(repositoryId, userId);

        if (repository.isPrivateRepository()) {
            throw new IllegalArgumentException(
                    "Private repositories are not supported");
        }

        if (repository.getIndexingStatus().isInProgress() && !isStale(repository)) {
            throw new RepositoryConflictException(
                    "Repository is already being indexed");
        }

        repository.setIndexGeneration(repository.getIndexGeneration() + 1);
        repository.markStatus(IndexingStatus.IMPORTING, "Queued for re-indexing");

        outboxService.enqueue(
                RepositoryEvent.of(RepositoryEventType.INDEX_REQUESTED, repository));

        return RepositoryResponse.from(repository);
    }

    /**
     * Deletes the repository now and queues removal of its vectors and files.
     * Chat access ends immediately because the access check reads this table.
     */
    @Transactional
    public void delete(UUID userId, UUID repositoryId) {

        Repository repository = repositoryAccess.findOwned(repositoryId, userId);

        outboxService.enqueue(
                RepositoryEvent.of(RepositoryEventType.DELETE_REQUESTED, repository));

        repositoryRepository.delete(repository);
    }

    @Transactional(readOnly = true)
    public List<RepositoryResponse> getUserRepositories(UUID userId) {
        return repositoryRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(RepositoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean existsByWorkspaceIdAndUserId(UUID workspaceId, UUID userId) {
        return repositoryRepository.existsByWorkspaceIdAndUserId(workspaceId, userId);
    }

    static String keyOf(String owner, String name) {
        return (owner + "/" + name).toLowerCase(Locale.ROOT);
    }

    private void ensureNotImported(UUID userId, String repositoryKey) {
        if (repositoryRepository.existsByUserIdAndRepositoryKey(userId, repositoryKey)) {
            throw new RepositoryConflictException("Repository already imported");
        }
    }

    private static boolean isStale(Repository repository) {
        Instant updatedAt = repository.getStatusUpdatedAt();
        return updatedAt == null
                || updatedAt.isBefore(Instant.now().minus(STALE_INDEXING_AFTER));
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
