package com.devansh.ai.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import dev.langchain4j.exception.LangChain4jException;
import dev.langchain4j.exception.RateLimitException;

/**
 * Returns every error as an RFC 7807 ProblemDetail. Spring MVC exceptions,
 * including ResponseStatusException, are handled by the base class.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RateLimitException.class)
    public ProblemDetail handleRateLimit(RateLimitException ex) {

        log.warn("Gemini rate limit reached: {}", ex.getMessage());

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The AI model is busy. Try again shortly.");
    }

    @ExceptionHandler(LangChain4jException.class)
    public ProblemDetail handleModelFailure(LangChain4jException ex) {

        log.error("Gemini request failed", ex);

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_GATEWAY,
                "The AI model request failed. Try again later.");
    }

    @ExceptionHandler(RestClientException.class)
    public ProblemDetail handleDependencyFailure(RestClientException ex) {

        // Chroma or repo-service is down, slow, or returned an error
        log.error("Backend dependency call failed", ex);

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "A backend service is unavailable. Try again later.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {

        log.error("Unhandled exception", ex);

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        Map<String, String> errors = new LinkedHashMap<>();

        ex.getBindingResult()
                .getFieldErrors()
                .forEach(error -> errors.putIfAbsent(
                        error.getField(),
                        error.getDefaultMessage()
                ));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, validationSummary(errors));

        problem.setProperty("errors", errors);

        return ResponseEntity.badRequest().body(problem);
    }

    private static String validationSummary(Map<String, String> errors) {

        if (errors.isEmpty()) {
            return "Invalid request";
        }

        Map.Entry<String, String> first = errors.entrySet().iterator().next();

        return first.getKey() + " " + first.getValue();
    }
}
