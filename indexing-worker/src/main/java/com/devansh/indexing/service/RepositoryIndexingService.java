package com.devansh.indexing.service;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.devansh.indexing.chunking.ChunkingService;
import com.devansh.indexing.embedding.EmbeddingService;
import com.devansh.indexing.event.RepositoryEvent;
import com.devansh.indexing.github.GithubDownloader;
import com.devansh.indexing.model.IndexingContext;
import com.devansh.indexing.model.IndexingStatus;
import com.devansh.indexing.model.SourceDocument;
import com.devansh.indexing.parser.RepositoryParserService;
import com.devansh.indexing.util.ZipExtractor;
import com.devansh.indexing.vectorstore.VectorStore;
import com.devansh.indexing.workspace.RepositoryLayoutManager;
import com.devansh.indexing.workspace.Workspace;
import com.devansh.indexing.workspace.WorkspaceManager;

/**
 * Runs the import pipeline: download, extract, parse, chunk, embed, store.
 *
 * <p>Safe to run more than once for the same event: the workspace directory
 * is wiped before and after, chunk ids are deterministic, and the vector
 * store replaces the workspace's vectors rather than appending. Failures are
 * rethrown; the Kafka error handler retries them and, once retries run out,
 * publishes FAILED and sends the event to the dead-letter topic.
 */
@Service
public class RepositoryIndexingService {

    private static final Logger log =
            LoggerFactory.getLogger(RepositoryIndexingService.class);

    private final WorkspaceManager workspaceManager;
    private final GithubDownloader githubDownloader;
    private final ZipExtractor zipExtractor;
    private final RepositoryLayoutManager repositoryLayoutManager;
    private final RepositoryParserService repositoryParserService;
    private final ChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final VectorStore vectorStore;
    private final IndexingStatusService statusService;

    public RepositoryIndexingService(
            WorkspaceManager workspaceManager,
            GithubDownloader githubDownloader,
            ZipExtractor zipExtractor,
            RepositoryLayoutManager repositoryLayoutManager,
            RepositoryParserService repositoryParserService,
            ChunkingService chunkingService,
            EmbeddingService embeddingService,
            VectorStore vectorStore,
            IndexingStatusService statusService
    ) {
        this.workspaceManager = workspaceManager;
        this.githubDownloader = githubDownloader;
        this.zipExtractor = zipExtractor;
        this.repositoryLayoutManager = repositoryLayoutManager;
        this.repositoryParserService = repositoryParserService;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.vectorStore = vectorStore;
        this.statusService = statusService;
    }

    public void indexRepository(RepositoryEvent event) {

        UUID repositoryId = event.repositoryId();
        UUID workspaceId = event.workspaceId();

        if (statusService.isAlreadyIndexed(event)) {
            log.info("Skipping repository {} generation {}: already indexed",
                    repositoryId, event.generation());
            return;
        }

        String runId = UUID.randomUUID().toString();

        log.info("Indexing repository {} ({}/{}) generation {}, run {}",
                repositoryId, event.owner(), event.repositoryName(),
                event.generation(), runId);

        try {
            statusService.publish(event, IndexingStatus.INDEXING,
                    "Downloading repository");

            Workspace workspace = workspaceManager.createCleanWorkspace(workspaceId);

            Path zipPath = githubDownloader.downloadRepository(
                    workspace,
                    event.owner(),
                    event.repositoryName(),
                    event.defaultBranch()
            );

            Path extractedDirectory = zipExtractor.extract(workspace, zipPath);

            repositoryLayoutManager.normalizeRepository(workspace, extractedDirectory);

            statusService.publish(event, IndexingStatus.INDEXING,
                    "Parsing repository");

            List<SourceDocument> documents =
                    repositoryParserService.parseRepository(workspace);

            IndexingContext context = IndexingContext.builder()
                    .workspace(workspace)
                    .documents(documents)
                    .build();

            context = chunkingService.chunkDocuments(context);

            log.info("Repository {}: {} files, {} chunks",
                    repositoryId, documents.size(), context.getChunks().size());

            statusService.publish(event, IndexingStatus.INDEXING,
                    "Generating embeddings for " + context.getChunks().size()
                            + " chunks");

            context = embeddingService.generateEmbeddings(context);

            statusService.publish(event, IndexingStatus.INDEXING,
                    "Storing vectors");

            vectorStore.replaceWorkspace(workspaceId, runId, context.getChunks());

            statusService.publish(event, IndexingStatus.READY,
                    "Indexed " + documents.size() + " files");

            log.info("Repository {} indexed", repositoryId);

        } catch (RuntimeException e) {
            log.warn("Indexing attempt failed for repository {}: {}",
                    repositoryId, e.toString());
            throw e;

        } finally {
            deleteWorkspaceQuietly(workspaceId);
        }
    }

    /**
     * Removes everything the worker holds for a deleted repository. Safe to
     * repeat: deleting what is already gone is a no-op.
     */
    public void deleteRepository(RepositoryEvent event) {

        vectorStore.deleteWorkspace(event.workspaceId());

        deleteWorkspaceQuietly(event.workspaceId());

        statusService.forget(event.repositoryId());

        log.info("Deleted vectors and files of repository {}", event.repositoryId());
    }

    private void deleteWorkspaceQuietly(UUID workspaceId) {
        try {
            workspaceManager.deleteWorkspace(workspaceId);
        } catch (RuntimeException e) {
            // Disk cleanup must not turn a finished job into a failure
            log.warn("Could not delete workspace {}: {}", workspaceId, e.toString());
        }
    }

}
