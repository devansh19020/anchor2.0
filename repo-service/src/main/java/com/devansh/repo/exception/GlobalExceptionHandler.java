package com.devansh.repo.exception;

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
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Returns every error as an RFC 7807 ProblemDetail. Spring MVC exceptions
 * (missing headers, malformed JSON, bad path variables, ...) are handled by
 * the base class.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RepositoryNotFoundException.class)
    public ProblemDetail handleRepositoryNotFound(
            RepositoryNotFoundException ex) {

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(RepositoryAccessDeniedException.class)
    public ProblemDetail handleAccessDenied(
            RepositoryAccessDeniedException ex) {

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(RepositoryConflictException.class)
    public ProblemDetail handleConflict(RepositoryConflictException ex) {

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(GithubApiException.class)
    public ProblemDetail handleGithubApi(GithubApiException ex) {

        log.warn("GitHub API failure: {}", ex.getMessage(), ex.getCause());

        return ProblemDetail.forStatusAndDetail(
                ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, ex.getMessage());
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
