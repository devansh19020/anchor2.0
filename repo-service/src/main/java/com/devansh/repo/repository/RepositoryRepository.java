package com.devansh.repo.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.devansh.repo.model.IndexingStatus;
import com.devansh.repo.model.Repository;

public interface RepositoryRepository
        extends JpaRepository<Repository, UUID> {

    List<Repository> findByUserIdOrderByCreatedAtDesc(UUID userId);

    boolean existsByUserIdAndRepositoryKey(UUID userId, String repositoryKey);

    boolean existsByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    /**
     * Applies a status reported by the worker, unless it comes from an older
     * indexing run (generation) or is older than the stored status. Returns
     * the number of rows updated (0 when ignored or the repository is gone).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Repository r
               set r.indexingStatus = :status,
                   r.statusMessage = :message,
                   r.statusUpdatedAt = :updatedAt
             where r.id = :id
               and r.indexGeneration = :generation
               and (r.statusUpdatedAt is null or r.statusUpdatedAt <= :updatedAt)
            """)
    int applyWorkerStatus(
            @Param("id") UUID id,
            @Param("generation") long generation,
            @Param("status") IndexingStatus status,
            @Param("message") String message,
            @Param("updatedAt") Instant updatedAt
    );
}
