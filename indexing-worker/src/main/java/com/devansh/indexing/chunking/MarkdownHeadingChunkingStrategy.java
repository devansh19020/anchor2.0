package com.devansh.indexing.chunking;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.devansh.indexing.model.Language;
import com.devansh.indexing.model.SourceDocument;
import com.devansh.indexing.properties.ChunkingProperties;

/**
 * Splits Markdown at ATX headings (# ... ######), ignoring headings inside
 * fenced code blocks. Small sections are merged; large ones are split into
 * line windows that keep the heading as their symbol.
 */
@Component
public class MarkdownHeadingChunkingStrategy implements ChunkingStrategy {

    private static final Pattern HEADING =
            Pattern.compile("^ {0,3}(#{1,6})\\s+(.+?)\\s*#*\\s*$");

    private final ChunkingProperties properties;

    public MarkdownHeadingChunkingStrategy(ChunkingProperties properties) {
        properties.validate();
        this.properties = properties;
    }

    @Override
    public boolean supports(Language language) {
        return language == Language.MARKDOWN;
    }

    @Override
    public List<ChunkSpan> split(SourceDocument document) {
        String[] lines = LineChunker.lines(document.getContent());

        List<Segment> segments = new ArrayList<>();
        int sectionStart = 0;
        String sectionTitle = null;
        String openFence = null;

        for (int i = 0; i < lines.length; i++) {
            String trimmed = lines[i].trim();

            if (openFence == null) {
                if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                    openFence = trimmed.substring(0, 3);
                    continue;
                }
            } else {
                if (trimmed.startsWith(openFence)) {
                    openFence = null;
                }
                continue;
            }

            Matcher heading = HEADING.matcher(lines[i]);

            if (heading.matches()) {
                if (i > sectionStart) {
                    segments.add(new Segment(sectionStart, i, sectionTitle));
                }
                sectionStart = i;
                sectionTitle = heading.group(2);
            }
        }

        segments.add(new Segment(sectionStart, lines.length, sectionTitle));

        // A section larger than one chunk is split, not kept whole
        return LineChunker.group(
                lines,
                segments,
                properties.getChunkSize(),
                properties.getChunkSize(),
                properties.getOverlap()
        );
    }
}
