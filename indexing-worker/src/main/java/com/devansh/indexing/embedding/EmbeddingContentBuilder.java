package com.devansh.indexing.embedding;

import org.springframework.stereotype.Component;

import com.devansh.indexing.model.CodeChunk;
import com.devansh.indexing.model.SourceFile;

/**
 * Text that is embedded for a chunk: a short header locating the code,
 * followed by the code itself. The header lets a question like "where is X
 * configured" match by path and symbol, not only by content.
 */
@Component
public class EmbeddingContentBuilder {

    public String build(CodeChunk chunk) {

        SourceFile file = chunk.getSourceFile();
        StringBuilder text = new StringBuilder();

        text.append("File: ").append(file.getPath()).append('\n');
        text.append("Language: ").append(file.getLanguage()).append('\n');

        if (isPresent(file.getPackageName())) {
            text.append("Package: ").append(file.getPackageName()).append('\n');
        }

        if (isPresent(chunk.getSymbol())) {
            text.append("Symbol: ").append(chunk.getSymbol()).append('\n');
        }

        text.append("Lines: ")
                .append(chunk.getStartLine())
                .append('-')
                .append(chunk.getEndLine())
                .append("\n\n");

        text.append(chunk.getContent());

        return text.toString();
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

}
