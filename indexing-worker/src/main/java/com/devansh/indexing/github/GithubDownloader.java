package com.devansh.indexing.github;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.devansh.indexing.exception.NonRetryableIndexingException;
import com.devansh.indexing.exception.RepositoryDownloadException;
import com.devansh.indexing.properties.GithubProperties;
import com.devansh.indexing.workspace.Workspace;

@Component
public class GithubDownloader {

    // Archives larger than this are rejected instead of filling the disk
    private static final long MAX_DOWNLOAD_BYTES = 200L * 1024 * 1024;

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

    // Large archives can take a while to stream
    private static final Duration READ_TIMEOUT = Duration.ofMinutes(5);

    private final RestClient restClient;
    private final GithubProperties githubProperties;

    public GithubDownloader(
            RestClient.Builder builder,
            GithubProperties properties
    ) {

        this.githubProperties = properties;

        // GitHub answers zipball requests with a redirect to codeload.github.com
        HttpClient httpClient =
                HttpClient.newBuilder()
                        .followRedirects(
                                HttpClient.Redirect.NORMAL
                        )
                        .connectTimeout(CONNECT_TIMEOUT)
                        .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(
                        httpClient
                );

        requestFactory.setReadTimeout(READ_TIMEOUT);

        this.restClient = builder
                .requestFactory(requestFactory)
                .baseUrl(
                        properties.getApi().getBaseUrl()
                )
                .defaultHeader(
                        "Accept",
                        "application/vnd.github+json"
                )
                .defaultHeader(
                        "User-Agent",
                        "Anchor-App"
                )
                .build();
    }

    public Path downloadRepository(
            Workspace workspace,
            String owner,
            String repository,
            String branch
    ) {

        Path zipPath =
                workspace.getRootPath()
                        .resolve("repository.zip");

        try {
            Files.createDirectories(
                    workspace.getRootPath()
            );
        } catch (IOException ex) {
            throw new RepositoryDownloadException(
                    "Failed to create workspace directory",
                    ex
            );
        }

        restClient.get()
                .uri(
                        "/repos/{owner}/{repo}/zipball/{branch}",
                        owner,
                        repository,
                        branch
                )
                .headers(headers -> {

                    String token =
                            githubProperties.getToken();

                    if (token != null &&
                            !token.isBlank()) {

                        headers.setBearerAuth(token);
                    }
                })
                .exchange((request, response) -> {

                    int status = response.getStatusCode().value();

                    if (status == 404 || status == 410 || status == 451) {
                        // Retrying cannot help: the repository or branch is
                        // gone, or GitHub blocks it
                        throw new NonRetryableIndexingException(
                                "GitHub repository " + owner + "/" + repository
                                        + " or its branch is no longer available"
                        );
                    }

                    if (response.getStatusCode().isError()) {
                        // Rate limits (403/429) and GitHub outages are worth retrying
                        throw new RepositoryDownloadException(
                                "GitHub returned " + status + " for "
                                        + owner + "/" + repository
                        );
                    }

                    // Stream straight to disk rather than buffering the
                    // whole archive in memory
                    try (InputStream inputStream = response.getBody();
                         OutputStream outputStream =
                                 Files.newOutputStream(zipPath)) {

                        copyWithLimit(inputStream, outputStream);
                    }

                    return null;
                });

        return zipPath;
    }

    private static void copyWithLimit(
            InputStream inputStream,
            OutputStream outputStream
    ) throws IOException {

        byte[] buffer = new byte[64 * 1024];
        long total = 0;
        int read;

        while ((read = inputStream.read(buffer)) != -1) {

            total += read;

            if (total > MAX_DOWNLOAD_BYTES) {
                throw new NonRetryableIndexingException(
                        "Repository archive exceeds the "
                                + (MAX_DOWNLOAD_BYTES / (1024 * 1024))
                                + " MB limit"
                );
            }

            outputStream.write(buffer, 0, read);
        }
    }
}
