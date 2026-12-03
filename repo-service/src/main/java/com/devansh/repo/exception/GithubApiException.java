package com.devansh.repo.exception;

import org.springframework.http.HttpStatus;

/**
 * A GitHub API failure that is not "repository not found", such as rate
 * limiting or an outage. Carries the status ANCHOR returns to its client.
 */
public class GithubApiException extends RuntimeException {

    private final HttpStatus status;

    public GithubApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public GithubApiException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
