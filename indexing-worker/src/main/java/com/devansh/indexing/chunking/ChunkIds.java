package com.devansh.indexing.chunking;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Deterministic chunk ids: the same workspace, file, chunk index and index
 * version always give the same id. Re-running a job (Kafka redelivery,
 * retry) therefore overwrites vectors instead of duplicating them.
 */
public final class ChunkIds {

    private ChunkIds() {
    }

    public static String of(
            UUID workspaceId,
            String path,
            int chunkIndex,
            int indexVersion
    ) {
        String key = workspaceId + "|" + path + "|" + chunkIndex + "|v" + indexVersion;

        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
