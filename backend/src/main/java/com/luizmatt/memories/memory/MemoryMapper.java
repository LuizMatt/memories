package com.luizmatt.memories.memory;

import com.luizmatt.memories.memory.dto.MemoryResponse;
import com.luizmatt.memories.memory.dto.MemorySummaryResponse;
import org.springframework.stereotype.Component;

@Component
public class MemoryMapper {

	private static final String FILES_BASE_PATH = "/api/v1/files/";

	public MemoryResponse toResponse(Memory memory) {
		return toResponse(memory, 0L);
	}

	public MemoryResponse toResponse(Memory memory, long commentCount) {
		return new MemoryResponse(
			memory.getId(),
			memory.getTitle(),
			memory.getDescription(),
			FILES_BASE_PATH + memory.getImageKey(),
			memory.isFavorite(),
			commentCount,
			memory.getCreatedAt(),
			memory.getUpdatedAt()
		);
	}

	public MemorySummaryResponse toSummaryResponse(Memory memory) {
		return toSummaryResponse(memory, 0L);
	}

	public MemorySummaryResponse toSummaryResponse(Memory memory, long commentCount) {
		return new MemorySummaryResponse(
			memory.getId(),
			memory.getTitle(),
			FILES_BASE_PATH + memory.getImageKey(),
			memory.isFavorite(),
			commentCount,
			memory.getCreatedAt()
		);
	}
}
