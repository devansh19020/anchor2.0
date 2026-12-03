package com.devansh.indexing.service;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import com.devansh.indexing.chunking.ChunkingService;
import com.devansh.indexing.embedding.EmbeddingService;
import com.devansh.indexing.event.RepositoryImportedEvent;
import com.devansh.indexing.exception.RepositoryDownloadException;
import com.devansh.indexing.github.GithubDownloader;
import com.devansh.indexing.model.IndexingContext;
import com.devansh.indexing.model.IndexingStatus;
import com.devansh.indexing.model.SourceDocument;
import com.devansh.indexing.parser.RepositoryParserService;
import com.devansh.indexing.util.ZipExtractor;
import com.devansh.indexing.vectorstore.VectorStore;
import com.devansh.indexing.workspace.RepositoryLayoutManager;
import com.devansh.indexing.workspace.Workspace;
import com.devansh.indexing.workspace.WorkspaceCleaner;
import com.devansh.indexing.workspace.WorkspaceManager;

import dev.langchain4j.exception.LangChain4jException;
import dev.langchain4j.exception.RateLimitException;

@Service
public class RepositoryIndexingService {

    private static final Logger log =
            LoggerFactory.getLogger(RepositoryIndexingService.class);

    private final WorkspaceManager workspaceManager;
    private final GithubDownloader githubDownloader;
    private final ZipExtractor zipExtractor;
    private final RepositoryLayoutManager repositoryLayoutManager;
    private final WorkspaceCleaner workspaceCleaner;
    private final RepositoryParserService repositoryParserService;
    private final ChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final VectorStore vectorStore;
    private final IndexingStatusService indexingStatusService;

    public RepositoryIndexingService(
            WorkspaceManager workspaceManager,
            GithubDownloader githubDownloader,
            ZipExtractor zipExtractor,
            RepositoryLayoutManager repositoryLayoutManager,
            WorkspaceCleaner workspaceCleaner,
            RepositoryParserService repositoryParserService,
            ChunkingService chunkingService,
            EmbeddingService embeddingService,
            VectorStore vectorStore,
            IndexingStatusService indexingStatusService
    ) {
        this.workspaceManager = workspaceManager;
        this.githubDownloader = githubDownloader;
        this.zipExtractor = zipExtractor;
        this.repositoryLayoutManager = repositoryLayoutManager;
        this.workspaceCleaner = workspaceCleaner;
        this.repositoryParserService = repositoryParserService;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.vectorStore = vectorStore;
        this.indexingStatusService = indexingStatusService;
    }

    public void indexRepository(
            RepositoryImportedEvent event
    ) {

        UUID workspaceId =
                        UUID.fromString(
                                event.getWorkspaceId()
                        );

        UUID repositoryId = event.getRepositoryId();

        try {
                indexingStatusService.updateStatus(
                        repositoryId,
                        IndexingStatus.INDEXING,
                        "Preparing repository"
                );

                Workspace workspace =
                        workspaceManager.createWorkspace(
                                workspaceId
                        );

                githubDownloader.downloadRepository(
                        workspace,
                        event.getOwner(),
                        event.getRepositoryName(),
                        event.getDefaultBranch()
                );

                log.info("Repository downloaded: {}", event.getRepositoryUrl());

                Path zipPath = workspace.getRootPath().resolve("repository.zip");
                Path extractedDirectory = zipExtractor.extract(workspace, zipPath);

                log.debug("Repository extracted: {}", repositoryId);

                repositoryLayoutManager.normalizeRepository(
                        workspace,
                        extractedDirectory
                );

                workspaceCleaner.delete(zipPath);
                workspaceCleaner.delete(extractedDirectory);

                indexingStatusService.updateStatus(
                        repositoryId,
                        IndexingStatus.INDEXING,
                        "Parsing repository"
                );


                List<SourceDocument> documents =
                repositoryParserService.parseRepository(workspace);

                log.info("Repository parsed: {} documents", documents.size());

                IndexingContext context = IndexingContext.builder()
                        .workspace(workspace)
                        .documents(documents)
                        .build();

                context = chunkingService.chunkDocuments(context);

                log.info("Chunks created: {}", context.getChunks().size());

                context = embeddingService.generateEmbeddings(context);

                indexingStatusService.updateStatus(
                        repositoryId,
                        IndexingStatus.INDEXING,
                        "Storing vectors"
                );

                log.info("Embedding generation completed");

                vectorStore.store(context.getChunks());

                log.info("Chunks stored in ChromaDB for repository {}", repositoryId);
                indexingStatusService.updateStatus(
                        repositoryId,
                        IndexingStatus.READY,
                        "Indexing completed"
                );
        } catch (Exception e) {
                log.error("Indexing failed for repository {}", repositoryId, e);

                indexingStatusService.updateStatus(
                        repositoryId,
                        IndexingStatus.FAILED,
                        failureReason(e)
                );

                throw e;
        }
    }

    /**
     * A message safe to show users: known failures keep their message,
     * anything else gets a generic one so internal details (file paths,
     * stack traces) stay in the logs.
     */
    private static String failureReason(Exception e) {

        if (e instanceof RepositoryDownloadException) {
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

}
