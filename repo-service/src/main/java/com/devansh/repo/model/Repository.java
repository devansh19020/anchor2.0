package com.devansh.repo.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * An imported GitHub repository. Schema: db/migration (Flyway).
 */
@Entity
@Table(name = "repositories")
public class Repository {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private UUID workspaceId;

    @Column(nullable = false)
    private String repositoryUrl;

    /** Lowercase owner/name; unique per user. */
    @Column(nullable = false)
    private String repositoryKey;

    @Column(nullable = false)
    private String owner;

    @Column(nullable = false)
    private String repositoryName;

    @Column(length = 1000)
    private String description;

    private String defaultBranch;

    private String language;

    private boolean privateRepository;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IndexingStatus indexingStatus;

    @Column(length = 1000)
    private String statusMessage;

    private Instant statusUpdatedAt;

    /** Increases on every re-index; see IndexingStatusEvent. */
    @Column(nullable = false)
    private long indexGeneration;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Repository() {
    }

    /** Sets a new status reported by this service (not by the worker). */
    public void markStatus(IndexingStatus status, String message) {
        this.indexingStatus = status;
        this.statusMessage = message;
        this.statusUpdatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public UUID getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(UUID workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getRepositoryUrl() {
        return repositoryUrl;
    }

    public void setRepositoryUrl(String repositoryUrl) {
        this.repositoryUrl = repositoryUrl;
    }

    public String getRepositoryKey() {
        return repositoryKey;
    }

    public void setRepositoryKey(String repositoryKey) {
        this.repositoryKey = repositoryKey;
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public String getRepositoryName() {
        return repositoryName;
    }

    public void setRepositoryName(String repositoryName) {
        this.repositoryName = repositoryName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDefaultBranch() {
        return defaultBranch;
    }

    public void setDefaultBranch(String defaultBranch) {
        this.defaultBranch = defaultBranch;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public boolean isPrivateRepository() {
        return privateRepository;
    }

    public void setPrivateRepository(boolean privateRepository) {
        this.privateRepository = privateRepository;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public IndexingStatus getIndexingStatus() {
        return indexingStatus;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public Instant getStatusUpdatedAt() {
        return statusUpdatedAt;
    }

    public long getIndexGeneration() {
        return indexGeneration;
    }

    public void setIndexGeneration(long indexGeneration) {
        this.indexGeneration = indexGeneration;
    }
}
