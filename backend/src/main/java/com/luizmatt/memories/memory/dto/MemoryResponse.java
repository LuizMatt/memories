package com.luizmatt.memories.memory.dto;

import java.time.Instant;
import java.util.UUID;

public record MemoryResponse(
	UUID id,
	String title,
	String description,
	String imageUrl,
	boolean favorite,
	long commentCount,
	Instant createdAt,
	Instant updatedAt
) {
}
