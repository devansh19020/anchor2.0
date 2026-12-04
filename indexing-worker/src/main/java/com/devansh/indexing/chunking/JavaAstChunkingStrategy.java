package com.devansh.indexing.chunking;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.devansh.indexing.model.Language;
import com.devansh.indexing.model.SourceDocument;
import com.devansh.indexing.properties.ChunkingProperties;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;

/**
 * Splits Java source along its structure: each method or constructor is a
 * unit, and the code around them (package, imports, class declaration,
 * fields) forms the units in between. Small neighbouring units are packed
 * together up to chunk-size; a method up to max-symbol-size stays whole;
 * anything larger is split into line windows. Every chunk is a contiguous
 * line range and is labelled with the methods it contains.
 *
 * <p>Files JavaParser cannot parse fall back to plain line windows.
 */
@Component
public class JavaAstChunkingStrategy implements ChunkingStrategy {

    private static final Logger log =
            LoggerFactory.getLogger(JavaAstChunkingStrategy.class);

    private final ChunkingProperties properties;

    public JavaAstChunkingStrategy(ChunkingProperties properties) {
        properties.validate();
        this.properties = properties;
    }

    @Override
    public boolean supports(Language language) {
        return language == Language.JAVA;
    }

    @Override
    public List<ChunkSpan> split(SourceDocument document) {

        String content = document.getContent();
        String[] lines = LineChunker.lines(content);

        Optional<CompilationUnit> unit = parse(content);

        if (unit.isEmpty()) {
            log.debug("Falling back to line windows for {}",
                    document.getSourceFile().getPath());

            return LineChunker.windows(lines, 0, lines.length, null,
                    properties.getChunkSize(), properties.getOverlap());
        }

        List<Segment> segments = new ArrayList<>();

        addSegments(
                segments,
                0,
                lines.length,
                null,
                unit.get().getTypes()
        );

        return LineChunker.group(
                lines,
                segments,
                properties.getChunkSize(),
                properties.getMaxSymbolSize(),
                properties.getOverlap()
        );
    }

    /**
     * Cuts lines [from, to) into segments around the given member blocks.
     * Methods and constructors with a body become their own segment, nested
     * types are cut recursively, and the lines between them are segments
     * named after the enclosing type. The segments cover [from, to) exactly.
     */
    private void addSegments(
            List<Segment> segments,
            int from,
            int to,
            String owner,
            List<? extends BodyDeclaration<?>> members
    ) {
        int cursor = from;

        List<BodyDeclaration<?>> blocks = new ArrayList<>();

        for (BodyDeclaration<?> member : members) {
            if ((isCallableWithBody(member) || member instanceof TypeDeclaration<?>)
                    && member.getRange().isPresent()) {
                blocks.add(member);
            }
        }

        blocks.sort(Comparator.comparingInt(JavaAstChunkingStrategy::firstLine));

        for (BodyDeclaration<?> block : blocks) {

            // 0-based, clamped to this range
            int blockFrom = Math.max(cursor, firstLine(block) - 1);
            int blockTo = Math.min(to, block.getRange().get().end.line);

            if (blockFrom >= blockTo) {
                continue;
            }

            if (blockFrom > cursor) {
                segments.add(new Segment(cursor, blockFrom, owner));
            }

            if (block instanceof TypeDeclaration<?> type) {

                String typeName = owner == null
                        ? type.getNameAsString()
                        : owner + "." + type.getNameAsString();

                addSegments(
                        segments,
                        blockFrom,
                        blockTo,
                        typeName,
                        type.getMembers()
                );

            } else {
                CallableDeclaration<?> callable = (CallableDeclaration<?>) block;

                String name = owner == null
                        ? callable.getNameAsString()
                        : owner + "#" + callable.getNameAsString();

                segments.add(new Segment(blockFrom, blockTo, name));
            }

            cursor = blockTo;
        }

        if (cursor < to) {
            segments.add(new Segment(cursor, to, owner));
        }
    }

    private static boolean isCallableWithBody(BodyDeclaration<?> member) {
        if (member instanceof MethodDeclaration method) {
            return method.getBody().isPresent();
        }
        return member instanceof CallableDeclaration<?>;
    }

    /** First line of a node including its Javadoc or comment, 1-based. */
    private static int firstLine(Node node) {
        int line = node.getRange().map(range -> range.begin.line).orElse(1);

        return node.getComment()
                .flatMap(Node::getRange)
                .map(range -> Math.min(range.begin.line, line))
                .orElse(line);
    }

    private static Optional<CompilationUnit> parse(String content) {
        try {
            // JavaParser instances are not thread-safe; the listener runs
            // several consumers, so each parse gets its own
            JavaParser parser = new JavaParser(new ParserConfiguration()
                    .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));

            ParseResult<CompilationUnit> result = parser.parse(content);

            return result.isSuccessful() ? result.getResult() : Optional.empty();

        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
