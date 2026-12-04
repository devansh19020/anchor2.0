package com.devansh.indexing.exception;

/**
 * A failure that will fail the same way on every attempt (repository gone,
 * archive too large, invalid event). The Kafka error handler sends it
 * straight to the dead-letter topic instead of retrying.
 *
 * <p>The message is shown to users, so keep it free of internal details.
 */
public class NonRetryableIndexingException extends RuntimeException {

    public NonRetryableIndexingException(String message) {
        super(message);
    }

    public NonRetryableIndexingException(String message, Throwable cause) {
        super(message, cause);
    }
}
