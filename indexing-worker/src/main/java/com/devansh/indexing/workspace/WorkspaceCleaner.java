package com.devansh.indexing.workspace;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

@Component
public class WorkspaceCleaner {

    public void delete(Path path) {

        if (path == null || !Files.exists(path)) {
            return;
        }

        // try-with-resources: Files.walk holds open directory handles
        try (Stream<Path> files = Files.walk(path)) {

            files
                    .sorted(Comparator.reverseOrder())
                    .forEach(file -> {

                        try {

                            Files.deleteIfExists(file);

                        } catch (IOException ex) {

                            throw new RuntimeException(ex);

                        }

                    });

        } catch (IOException ex) {

            throw new RuntimeException(
                    "Failed to delete " + path,
                    ex
            );

        }

    }

}