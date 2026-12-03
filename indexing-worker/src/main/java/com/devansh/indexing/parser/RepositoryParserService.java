package com.devansh.indexing.parser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.devansh.indexing.model.SourceDocument;
import com.devansh.indexing.workspace.Workspace;

@Service
public class RepositoryParserService {

    private static final Logger log =
            LoggerFactory.getLogger(RepositoryParserService.class);

    // Larger source files are almost always generated or vendored
    private static final long MAX_FILE_BYTES = 500_000;

    // Lines this long indicate minified or generated content
    private static final int MAX_LINE_LENGTH = 5_000;

    private static final List<String> SUPPORTED_EXTENSIONS = List.of(
            ".java",
            ".kt",
            ".js",
            ".ts",
            ".xml",
            ".yml",
            ".yaml",
            ".md"
    );

    private static final List<String> IGNORED_DIRECTORIES = List.of(
            ".git",
            "target",
            "build",
            "node_modules",
            ".idea",
            ".gradle"
    );

    private final ParserFactory parserFactory;

    public RepositoryParserService(ParserFactory parserFactory) {
        this.parserFactory = parserFactory;
    }

    public List<SourceDocument> parseRepository(Workspace workspace) {

        Path repositoryRoot = workspace.getSourcePath();

        if (!Files.exists(repositoryRoot)) {
            throw new RuntimeException(
                    "Repository source directory does not exist: "
                            + repositoryRoot
            );
        }

        List<Path> candidates;

        // try-with-resources: Files.walk holds open directory handles
        try (Stream<Path> paths = Files.walk(repositoryRoot)) {
            candidates = paths
                    .filter(Files::isRegularFile)
                    .filter(this::isSupportedFile)
                    .filter(path -> !isInsideIgnoredDirectory(path, repositoryRoot))
                    .toList();
        } catch (IOException e) {
            throw new RuntimeException(
                    "Failed to scan repository: "
                            + repositoryRoot,
                    e
            );
        }

        List<SourceDocument> documents = new ArrayList<>();
        int skipped = 0;

        for (Path file : candidates) {

            Path relativePath = repositoryRoot.relativize(file);

            try {
                long size = Files.size(file);

                if (size > MAX_FILE_BYTES) {
                    log.info("Skipping {}: {} bytes exceeds limit of {}",
                            relativePath, size, MAX_FILE_BYTES);
                    skipped++;
                    continue;
                }

                CodeParser parser =
                        parserFactory.getParser(
                                file.getFileName().toString()
                        );

                SourceDocument document =
                        parser.parse(
                                workspace.getWorkspaceId(),
                                repositoryRoot,
                                file
                        );

                if (isGeneratedOrBinary(document.getContent())) {
                    log.info("Skipping {}: looks minified, generated or binary",
                            relativePath);
                    skipped++;
                    continue;
                }

                documents.add(document);

            } catch (IOException | RuntimeException e) {
                // One unreadable file must not fail the whole repository
                log.warn("Skipping {}: {}", relativePath, e.toString());
                skipped++;
            }
        }

        log.info("Parsed {} files, skipped {} (workspace {})",
                documents.size(), skipped, workspace.getWorkspaceId());

        return documents;
    }

    private boolean isGeneratedOrBinary(String content) {

        if (content.indexOf('\0') >= 0) {
            return true;
        }

        int lineStart = 0;

        while (lineStart < content.length()) {
            int lineEnd = content.indexOf('\n', lineStart);

            if (lineEnd == -1) {
                lineEnd = content.length();
            }

            if (lineEnd - lineStart > MAX_LINE_LENGTH) {
                return true;
            }

            lineStart = lineEnd + 1;
        }

        return false;
    }

    private boolean isSupportedFile(Path file) {

        String fileName =
                file.getFileName()
                        .toString()
                        .toLowerCase();

        return SUPPORTED_EXTENSIONS.stream()
                .anyMatch(fileName::endsWith);
    }

    private boolean isInsideIgnoredDirectory(
            Path file,
            Path repositoryRoot
    ) {

        Path relativePath =
                repositoryRoot.relativize(file);

        for (Path part : relativePath) {

            if (IGNORED_DIRECTORIES.contains(
                    part.toString()
            )) {
                return true;
            }
        }

        return false;
    }
}