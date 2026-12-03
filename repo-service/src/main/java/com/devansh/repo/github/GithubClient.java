package com.devansh.repo.github;

import com.devansh.repo.dto.GithubRepositoryResponse;
import com.devansh.repo.exception.GithubApiException;
import com.devansh.repo.exception.RepositoryNotFoundException;
import com.devansh.repo.properties.GithubProperties;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class GithubClient {

    private final RestClient restClient;
    private final GithubProperties githubProperties;

    public GithubClient(
            RestClient.Builder builder,
            GithubProperties githubProperties
    ) {

        this.githubProperties = githubProperties;

        this.restClient = builder
                .baseUrl(
                        githubProperties
                                .getApi()
                                .getBaseUrl()
                )
                .build();
    }

    public GithubRepositoryResponse fetchRepository(
            String owner,
            String repository
    ) {

        try {

            return restClient.get()

                    .uri(
                            "/repos/{owner}/{repo}",
                            owner,
                            repository
                    )

                    .headers(headers -> {

                        String token =
                                githubProperties.getToken();

                        if (token != null &&
                                !token.isBlank()) {

                            headers.setBearerAuth(token);
                        }

                        headers.set(
                                "Accept",
                                "application/vnd.github+json"
                        );

                    })

                    .retrieve()

                    .onStatus(
                            HttpStatusCode::isError,
                            (request, response) -> {
                                throw toException(
                                        owner,
                                        repository,
                                        response.getStatusCode(),
                                        response.getHeaders()
                                );
                            }
                    )

                    .body(
                            GithubRepositoryResponse.class
                    );

        } catch (ResourceAccessException ex) {

            throw new GithubApiException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Could not reach GitHub. Try again later.",
                    ex
            );

        } catch (RestClientException ex) {

            throw new GithubApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Unexpected response from GitHub",
                    ex
            );
        }
    }

    private static RuntimeException toException(
            String owner,
            String repository,
            HttpStatusCode status,
            HttpHeaders headers
    ) {

        String name = owner + "/" + repository;

        if (status.value() == 404) {
            return new RepositoryNotFoundException(
                    "GitHub repository not found: " + name
            );
        }

        // GitHub signals rate limiting with 429, or with 403 and
        // X-RateLimit-Remaining: 0
        boolean rateLimited = status.value() == 429
                || (status.value() == 403
                    && "0".equals(headers.getFirst("X-RateLimit-Remaining")));

        if (rateLimited) {
            return new GithubApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "GitHub API rate limit reached. Try again later."
            );
        }

        if (status.value() == 401) {
            return new GithubApiException(
                    HttpStatus.BAD_GATEWAY,
                    "GitHub rejected the server's credentials"
            );
        }

        if (status.value() == 403 || status.value() == 451) {
            return new GithubApiException(
                    HttpStatus.BAD_GATEWAY,
                    "GitHub denied access to " + name
            );
        }

        if (status.is5xxServerError()) {
            return new GithubApiException(
                    HttpStatus.BAD_GATEWAY,
                    "GitHub is currently unavailable. Try again later."
            );
        }

        return new GithubApiException(
                HttpStatus.BAD_GATEWAY,
                "GitHub API error: " + status.value()
        );
    }
}
