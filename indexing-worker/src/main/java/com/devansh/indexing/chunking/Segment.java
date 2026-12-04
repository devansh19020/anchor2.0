package com.devansh.indexing.chunking;

/**
 * A structural unit of a file (method, section, import block, ...) as a
 * range of line indexes. Strategies cut a file into contiguous segments and
 * {@link LineChunker#group} packs them into chunks.
 *
 * @param from   first line index, 0-based inclusive
 * @param to     last line index, 0-based exclusive
 * @param symbol name for the segment; may be null
 */
record Segment(int from, int to, String symbol) {
}
