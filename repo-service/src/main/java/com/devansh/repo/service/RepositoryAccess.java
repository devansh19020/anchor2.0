package com.devansh.repo.service;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.devansh.repo.exception.RepositoryAccessDeniedException;
import com.devansh.repo.exception.RepositoryNotFoundException;
import com.devansh.repo.model.Repository;
import com.devansh.repo.repository.RepositoryRepository;

/** Loads a repository only for its owner. */
@Component
public class RepositoryAccess {

    private final RepositoryRepository repositoryRepository;

    public RepositoryAccess(RepositoryRepository repositoryRepository) {
        this.repositoryRepository = repositoryRepository;
    }

    public Repository findOwned(UUID repositoryId, UUID userId) {

        Repository repository = repositoryRepository.findById(repositoryId)
                .orElseThrow(() -> new RepositoryNotFoundException("Repository not found"));

        if (!repository.getUserId().equals(userId)) {
            throw new RepositoryAccessDeniedException(
                    "You do not have access to this repository");
        }

        return repository;
    }
}
