package com.devansh.indexing.chunking;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Line-based building blocks shared by every chunking strategy. Chunks are
 * always whole, contiguous lines, so each one maps to an exact line range
 * that can be cited as path:Lstart-Lend.
 */
final class LineChunker {

    private static final int MAX_SYMBOL_LENGTH = 200;

    private LineChunker() {
    }

    /** Splits content into lines, dropping the \r of CRLF endings. */
    static String[] lines(String content) {
        String[] lines = content.split("\n", -1);

        for (int i = 0; i < lines.length; i++) {
            if (lines[i].endsWith("\r")) {
                lines[i] = lines[i].substring(0, lines[i].length() - 1);
            }
        }

        // A trailing newline is not an extra empty line
        if (lines.length > 1 && lines[lines.length - 1].isEmpty()) {
            String[] trimmed = new String[lines.length - 1];
            System.arraycopy(lines, 0, trimmed, 0, trimmed.length);
            return trimmed;
        }

        return lines;
    }

    static int chars(String[] lines, int from, int to) {
        int total = 0;
        for (int i = from; i < to; i++) {
            total += lines[i].length() + 1;
        }
        return total;
    }

    static String text(String[] lines, int from, int to) {
        return String.join("\n", java.util.Arrays.asList(lines).subList(from, to));
    }

    /**
     * Cuts lines [from, to) into windows of at most chunkSize characters,
     * repeating up to overlap characters of trailing lines at the start of the
     * next window. A single line longer than chunkSize becomes its own window.
     * Blank windows are dropped.
     */
    static List<ChunkSpan> windows(
            String[] lines,
            int from,
            int to,
            String symbol,
            int chunkSize,
            int overlap
    ) {
        List<ChunkSpan> spans = new ArrayList<>();
        int start = from;

        while (start < to) {
            int end = start;
            int size = 0;

            // Always take at least one line so the loop advances
            while (end < to
                    && (end == start || size + lines[end].length() + 1 <= chunkSize)) {
                size += lines[end].length() + 1;
                end++;
            }

            addIfNotBlank(spans, lines, start, end, symbol);

            if (end >= to) {
                break;
            }

            // Step back over trailing lines for overlap, but never back to
            // start, which would repeat the same window forever
            int next = end;
            int overlapSize = 0;

            while (next - 1 > start
                    && overlapSize + lines[next - 1].length() + 1 <= overlap) {
                next--;
                overlapSize += lines[next].length() + 1;
            }

            start = next;
        }

        return spans;
    }

    /**
     * Packs contiguous segments into chunks: neighbours are merged while the
     * result stays within chunkSize, a segment up to maxSegmentSize is kept
     * whole on its own, and a larger one is split into line windows.
     */
    static List<ChunkSpan> group(
            String[] lines,
            List<Segment> segments,
            int chunkSize,
            int maxSegmentSize,
            int overlap
    ) {
        List<ChunkSpan> spans = new ArrayList<>();

        int groupFrom = -1;
        int groupTo = -1;
        int groupSize = 0;
        Set<String> groupSymbols = new LinkedHashSet<>();

        for (Segment segment : segments) {

            if (segment.from() >= segment.to()) {
                continue;
            }

            int size = chars(lines, segment.from(), segment.to());

            boolean fitsInGroup = groupFrom >= 0
                    && groupTo == segment.from()
                    && groupSize + size <= chunkSize;

            if (!fitsInGroup && groupFrom >= 0) {
                addIfNotBlank(spans, lines, groupFrom, groupTo, symbolOf(groupSymbols));
                groupFrom = -1;
                groupSize = 0;
                groupSymbols.clear();
            }

            if (size > maxSegmentSize) {
                spans.addAll(windows(lines, segment.from(), segment.to(),
                        segment.symbol(), chunkSize, overlap));
                continue;
            }

            if (size > chunkSize) {
                addIfNotBlank(spans, lines, segment.from(), segment.to(), segment.symbol());
                continue;
            }

            if (groupFrom < 0) {
                groupFrom = segment.from();
            }

            groupTo = segment.to();
            groupSize += size;

            if (segment.symbol() != null && !isBlankRange(lines, segment.from(), segment.to())) {
                groupSymbols.add(segment.symbol());
            }
        }

        if (groupFrom >= 0) {
            addIfNotBlank(spans, lines, groupFrom, groupTo, symbolOf(groupSymbols));
        }

        return spans;
    }

    private static boolean isBlankRange(String[] lines, int from, int to) {
        for (int i = from; i < to; i++) {
            if (!lines[i].isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static void addIfNotBlank(
            List<ChunkSpan> spans,
            String[] lines,
            int from,
            int to,
            String symbol
    ) {
        if (isBlankRange(lines, from, to)) {
            return;
        }

        spans.add(new ChunkSpan(from + 1, to, text(lines, from, to), symbol));
    }

    private static String symbolOf(Set<String> symbols) {
        String joined = String.join(", ",
                symbols.stream().filter(Objects::nonNull).toList());

        if (joined.isEmpty()) {
            return null;
        }

        return joined.length() <= MAX_SYMBOL_LENGTH
                ? joined
                : joined.substring(0, MAX_SYMBOL_LENGTH - 3) + "...";
    }
}
