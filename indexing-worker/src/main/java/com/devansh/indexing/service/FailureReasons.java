package com.devansh.indexing.service;

import org.springframework.web.client.RestClientException;

import com.devansh.indexing.exception.NonRetryableIndexingException;
import com.devansh.indexing.exception.RepositoryDownloadException;

import dev.langchain4j.exception.LangChain4jException;
import dev.langchain4j.exception.RateLimitException;

/**
 * Turns an indexing failure into a message safe to show users: known
 * failures keep their message, anything else gets a generic one so internal
 * details (file paths, stack traces) stay in the logs.
 */
public final class FailureReasons {

    private FailureReasons() {
    }

    public static String of(Throwable failure) {

        Throwable e = rootIndexingCause(failure);

        if (e instanceof NonRetryableIndexingException
                || e instanceof RepositoryDownloadException) {
            return "Indexing failed: " + e.getMessage();
        }

        if (e instanceof RateLimitException) {
            return "Indexing failed: the embedding service rate limit was "
                    + "exceeded. Try again later.";
        }

        if (e instanceof LangChain4jException) {
            return "Indexing failed: the embedding service returned an error.";
        }

        if (e instanceof RestClientException) {
            return "Indexing failed: the vector store could not be reached.";
        }

        return "Indexing failed due to an internal error.";
    }

    /** Unwraps Kafka's listener wrappers to the first exception we know. */
    private static Throwable rootIndexingCause(Throwable failure) {
        Throwable current = failure;

        while (current != null) {
            if (current instanceof NonRetryableIndexingException
                    || current instanceof RepositoryDownloadException
                    || current instanceof LangChain4jException
                    || current instanceof RestClientException) {
                return current;
            }
            current = current.getCause();
        }

        return failure;
    }
}
