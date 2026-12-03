# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

ANCHOR is a RAG platform for asking questions about GitHub repositories. It is a monorepo of five independent Spring Boot 3.5 / Java 21 Maven projects plus a React 19 + Vite frontend. There is no parent POM. Each service builds and runs on its own from its directory.

## Commands

Infrastructure (Kafka, Redis, ChromaDB) comes from the root `docker-compose.yml`:

```bash
docker compose up -d                        # kafka:9092, redis:6379, chroma:8000
docker compose --profile local-db up -d     # also a local Postgres (needs POSTGRES_PASSWORD in .env)
```

By default, user-service and repo-service connect to a remote Aiven Postgres hard-coded in their `application.properties`, not to the compose Postgres.

Backend: run these from a service directory (`api-gateway`, `user-service`, `repo-service`, `ai-service`, `indexing-worker`):

```bash
./mvnw spring-boot:run
./mvnw test
./mvnw test -Dtest=ClassName#methodName     # single test
./mvnw package
```

The only tests are the default `*ApplicationTests` context-load tests. They start the full Spring context, so they need the infrastructure and environment variables below.

Frontend, run from `frontend/`:

```bash
npm install
npm run dev      # :5173; Vite proxies /api -> http://localhost:8080
npm run build
npm run lint     # oxlint (.oxlintrc.json)
```

Environment variables the services read: `DB_PASSWORD` (user-service, repo-service), `GITHUB_TOKEN` (repo-service, indexing-worker), `GEMINI_API_KEY` (indexing-worker, ai-service), and optionally `CHROMA_HOST`, `CHROMA_PORT`, `CHROMA_COLLECTION_NAME` and `WORKSPACE_ROOT`.

## Architecture

Ports: gateway 8080, user 8081, repo 8082, ai 8083, indexing-worker 8084. Service URLs are hard-coded as `localhost`: in the gateway routes, and in `ai-service`'s `WorkspaceAccessService` (which calls repo-service at :8082).

### Auth and identity propagation

- `user-service` issues JWTs (`/api/users/register`, `/api/users/login`).
- `api-gateway` (Spring Cloud Gateway, reactive) routes `/api/users/**`, `/api/repositories/**` and `/api/chat/**` (see `application.properties`). `JwtAuthenticationFilter` validates the Bearer token on every non-public path. It strips any `X-User-Id` / `X-User-Role` headers the client sent and injects trusted ones.
- Downstream services do not validate JWTs. They trust `@RequestHeader("X-User-Id")`. Any new protected endpoint must therefore go through the gateway and read the user from that header.
- `jwt.secret` must be identical in `api-gateway` and `user-service`.
- When you add a public endpoint, also update `isPublicEndpoint` in the gateway filter.

### Import → index pipeline (async)

1. `repo-service` `POST /api/repositories/import`: validates the GitHub URL, fetches metadata from the GitHub API, saves a `Repository` (with owner `userId` and a `workspaceId`) to Postgres, and publishes a `RepositoryImportedEvent` to Kafka topic `repository.imported`, keyed by repositoryId.
2. `indexing-worker` (`consumer/RepositoryImportConsumer`) consumes the event, and `service/RepositoryIndexingService` runs the pipeline:
   - workspace dir under `WORKSPACE_ROOT`
   - GitHub zipball download → extract → normalize layout
   - parse (`parser/`)
   - chunk (`chunking/`, fixed-size 1000 chars with 200 overlap)
   - embed with Gemini via langchain4j (`embedding/`)
   - store in ChromaDB (`vectorstore/`)
3. Status is written to Redis key `anchor:indexing:{repositoryId}` as JSON (`IndexingStatusUpdate`, 7-day TTL): `INDEXING` → `READY` / `FAILED`. `repo-service` `RepositoryStatusService` reads the same key. If the key is missing it falls back to the DB status. The frontend polls `GET /api/repositories/{id}/status`.

**Cross-service contracts are duplicated by hand, not shared.** If you change one side, change the other:
- `RepositoryImportedEvent` exists in both repo-service and indexing-worker. The JSON is sent without type headers, and the consumer deserializes it via `spring.json.value.default.type`.
- The Redis key prefix and status JSON shape are shared by repo-service and indexing-worker.
- ChromaDB code (`ChromaClient`, `CollectionManager`, `ChromaConstants`, `ChromaProperties`, `GeminiProperties`) is duplicated between indexing-worker and ai-service. Both talk to Chroma's REST API directly, using `default_tenant` / `default_database` and one shared collection (`anchor-codebase`).
- Chunk metadata written in `ChromaDocumentMapper` (`workspaceId`, `fileName`, `language`, `className`, `chunkIndex`, …) is what ai-service filters and maps on.
- Both services must use the same Gemini embedding model (`gemini.embedding-model`).

### Chat (RAG)

`ai-service` `POST /api/chat` with `{workspaceId, question}`:

1. `ChatController` first calls repo-service `GET /api/repositories/workspaces/{workspaceId}/access` with `X-User-Id` to check ownership. A workspaceId alone must never grant access.
2. `RagChatService`: embeds the query (`QueryEmbeddingModel`), then `SearchService` queries Chroma with a `where: {workspaceId}` filter (`search.top-k`, `search.minimum-score`).
3. `PromptBuilder` builds the prompt, and Gemini (`GeminiChatModel`) answers. The response is `{answer, sources}`.

### Frontend

- `src/api/client.js` (`apiRequest`) is the single HTTP client. It reads the JWT from `sessionStorage` (`anchor_token`). On a 401 it clears the session and dispatches an `anchor_auth_unauthorized` window event, which `AuthContext` listens for.
- State lives in `context/AuthContext` and `context/RepositoryContext`. Chat history is client-side only (`hooks/useChatHistory`).
- Call backend services only through the gateway, i.e. relative `/api/...` paths.

### Indexing scope

The parser handles `.java`, `.kt`, `.js`, `.ts`, `.xml`, `.yml`/`.yaml` and `.md`. It skips `.git`, `target`, `build`, `node_modules`, `.idea` and `.gradle`. `ParserFactory` currently always returns `DefaultCodeParser`; language-specific parsers plug in there.
