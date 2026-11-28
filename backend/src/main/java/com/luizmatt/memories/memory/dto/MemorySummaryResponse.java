package com.luizmatt.memories.memory.dto;

import java.time.Instant;
import java.util.UUID;

public record MemorySummaryResponse(
	UUID id,
	String title,
	String imageUrl,
	boolean favorite,
	long commentCount,
	Instant createdAt
) {
}
