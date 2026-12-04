package com.devansh.ai.vectorstore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.devansh.ai.dto.chroma.QueryResponse;
import com.devansh.ai.model.RetrievedChunk;

@Component
public class QueryResultMapper {

    public List<RetrievedChunk> map(QueryResponse response) {

        List<RetrievedChunk> results = new ArrayList<>();

        if (response == null
                || response.getDocuments() == null
                || response.getDocuments().isEmpty()) {
            return results;
        }

        List<String> documents = response.getDocuments().get(0);
        List<Double> distances = response.getDistances().get(0);
        List<Map<String, Object>> metadatas = response.getMetadatas().get(0);

        for (int i = 0; i < documents.size(); i++) {

            Map<String, Object> metadata =
                    metadatas.get(i) == null ? Map.of() : metadatas.get(i);

            String path = asString(metadata.get("path"));

            results.add(new RetrievedChunk(
                    documents.get(i),
                    round(similarity(distances.get(i))),
                    asString(metadata.get("workspaceId")),
                    asString(metadata.get("chunkId")),
                    path != null ? path : asString(metadata.get("fileName")),
                    asInteger(metadata.get("startLine")),
                    asInteger(metadata.get("endLine")),
                    asString(metadata.get("symbol")),
                    asString(metadata.get("language")),
                    asString(metadata.get("packageName"))
            ));
        }

        return results;
    }

    /**
     * The collection uses cosine distance (1 - cosine similarity), so this
     * gives cosine similarity back: 1 is a perfect match, 0 unrelated.
     */
    static double similarity(Double distance) {
        return distance == null ? 0 : 1.0 - distance;
    }

    private static double round(double value) {
        return Math.round(value * 1000) / 1000.0;
    }

    private static String asString(Object value) {
        return value == null ? null : value.toString();
    }

    private static Integer asInteger(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof Number number) {
            return number.intValue();
        }

        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

}
