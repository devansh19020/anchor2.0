package com.devansh.indexing.dto.chroma;

import java.util.Map;

/** Body of Chroma's delete call: removes every record matching where. */
public record DeleteRecordsRequest(Map<String, Object> where) {
}
