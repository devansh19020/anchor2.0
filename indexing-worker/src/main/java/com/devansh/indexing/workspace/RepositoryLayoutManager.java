package com.devansh.indexing.workspace;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

@Component
public class RepositoryLayoutManager {

    public Path normalizeRepository(
            Workspace workspace,
            Path extractionDirectory
    ) {

        try {

            Path sourceDirectory =
                    workspace.getSourcePath();

            Files.createDirectories(sourceDirectory);

            Path githubRoot;

            try (Stream<Path> entries = Files.list(extractionDirectory)) {
                githubRoot = entries
                        .filter(Files::isDirectory)
                        .findFirst()
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Repository root not found."
                                ));
            }

            List<Path> topLevelEntries;

            try (Stream<Path> entries = Files.list(githubRoot)) {
                topLevelEntries = entries.toList();
            }

            for (Path path : topLevelEntries) {
                Files.move(
                        path,
                        sourceDirectory.resolve(
                                path.getFileName()
                        )
                );
            }

            return sourceDirectory;

        } catch (IOException ex) {

            throw new RuntimeException(
                    "Failed to normalize repository.",
                    ex
            );

        }

    }

}