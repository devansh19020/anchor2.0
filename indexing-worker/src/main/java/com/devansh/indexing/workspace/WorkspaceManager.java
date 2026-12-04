package com.devansh.indexing.workspace;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.devansh.indexing.exception.WorkspaceCreationException;
import com.devansh.indexing.properties.WorkspaceProperties;

@Component
public class WorkspaceManager {

    private final WorkspaceProperties workspaceProperties;
    private final WorkspaceCleaner workspaceCleaner;

    public WorkspaceManager(
            WorkspaceProperties workspaceProperties,
            WorkspaceCleaner workspaceCleaner
    ) {
        this.workspaceProperties = workspaceProperties;
        this.workspaceCleaner = workspaceCleaner;
    }

    /**
     * Creates an empty workspace directory. Files left by an earlier run that
     * crashed are removed first, otherwise moving the extracted repository
     * into source/ would fail on every retry.
     */
    public Workspace createCleanWorkspace(UUID workspaceId) {

        Path workspacePath = pathOf(workspaceId);

        try {
            workspaceCleaner.delete(workspacePath);

            Files.createDirectories(workspacePath);

            return Workspace.builder()
                    .workspaceId(workspaceId)
                    .rootPath(workspacePath)
                    .sourcePath(workspacePath.resolve("source"))
                    .createdAt(Instant.now())
                    .build();

        } catch (IOException | RuntimeException ex) {
            throw new WorkspaceCreationException(
                    "Failed to create workspace.", ex);
        }
    }

    /** Removes the workspace directory and everything in it, if present. */
    public void deleteWorkspace(UUID workspaceId) {
        workspaceCleaner.delete(pathOf(workspaceId));
    }

    private Path pathOf(UUID workspaceId) {
        return Path.of(workspaceProperties.getRootDirectory())
                .resolve(workspaceId.toString());
    }

}
