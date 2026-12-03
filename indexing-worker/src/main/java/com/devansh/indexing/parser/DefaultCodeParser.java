package com.devansh.indexing.parser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.devansh.indexing.model.Language;
import com.devansh.indexing.model.SourceDocument;
import com.devansh.indexing.model.SourceFile;

@Component
public class DefaultCodeParser implements CodeParser {

    private static final Pattern PACKAGE_DECLARATION =
            Pattern.compile("^\\s*package\\s+([\\w.]+)\\s*;?\\s*$");

    @Override
    public SourceDocument parse(
            UUID workspaceId,
            Path repositoryRoot,
            Path file
    ) throws IOException {

        // Decode leniently: invalid UTF-8 bytes become U+FFFD instead of
        // throwing MalformedInputException and failing the whole repository.
        String content = new String(
                Files.readAllBytes(file),
                StandardCharsets.UTF_8
        );

        String fileName = file.getFileName().toString();

        Path relativePath = repositoryRoot.relativize(file);

        SourceFile sourceFile = SourceFile.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspaceId)
                .fileName(fileName)
                .relativePath(relativePath)
                .language(detectLanguage(fileName))
                .packageName(extractPackage(content))
                .className(extractClassName(fileName))
                .build();

        return SourceDocument.builder()
                .sourceFile(sourceFile)
                .content(content)
                .build();
    }

    private Language detectLanguage(String originalFileName) {

        // Match RepositoryParserService.isSupportedFile, which is case-insensitive
        String fileName = originalFileName.toLowerCase(Locale.ROOT);

        if (fileName.endsWith(".java")) return Language.JAVA;

        if (fileName.endsWith(".kt")) return Language.KOTLIN;

        if (fileName.endsWith(".js")) return Language.JAVASCRIPT;

        if (fileName.endsWith(".ts")) return Language.TYPESCRIPT;

        if (fileName.endsWith(".xml")) return Language.XML;

        if (fileName.endsWith(".yml")
                || fileName.endsWith(".yaml")) {
            return Language.YAML;
        }

        if (fileName.endsWith(".md")) return Language.MARKDOWN;

        return Language.UNKNOWN;
    }

    private String extractPackage(String content) {

        for (String line : content.split("\n")) {

            Matcher matcher = PACKAGE_DECLARATION.matcher(line);

            if (matcher.matches()) {
                return matcher.group(1);
            }

        }

        return "";
    }

    private String extractClassName(String fileName) {

        int index = fileName.lastIndexOf('.');

        if (index == -1) {
            return fileName;
        }

        return fileName.substring(0, index);
    }

}