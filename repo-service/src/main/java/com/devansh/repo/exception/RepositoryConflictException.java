package com.devansh.repo.exception;

/** The request conflicts with the repository's current state (HTTP 409). */
public class RepositoryConflictException extends RuntimeException {

    public RepositoryConflictException(String message) {
        super(message);
    }
}
