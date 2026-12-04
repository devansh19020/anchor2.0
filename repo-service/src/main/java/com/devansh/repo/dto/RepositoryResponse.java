package com.devansh.repo.dto;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import com.devansh.repo.model.Repository;

public record RepositoryResponse(
        UUID id,
        UUID userId,
        UUID workspaceId,
        String repositoryUrl,
        String owner,
        String repositoryName,
        String description,
        String defaultBranch,
        String language,
        boolean privateRepository,
        String indexingStatus,
        String statusMessage,
        Instant statusUpdatedAt,
        LocalDateTime createdAt
) {

    public static RepositoryResponse from(Repository repository) {
        return new RepositoryResponse(
                repository.getId(),
                repository.getUserId(),
                repository.getWorkspaceId(),
                repository.getRepositoryUrl(),
                repository.getOwner(),
                repository.getRepositoryName(),
                repository.getDescription(),
                repository.getDefaultBranch(),
                repository.getLanguage(),
                repository.isPrivateRepository(),
                repository.getIndexingStatus().name(),
                repository.getStatusMessage(),
                repository.getStatusUpdatedAt(),
                repository.getCreatedAt()
        );
    }
}
