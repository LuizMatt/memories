package com.luizmatt.memories.memory.dto;

import jakarta.validation.constraints.Size;

public record UpdateMemoryRequest(
	@Size(min = 1, max = 120, message = "deve ter entre 1 e 120 caracteres")
	String title,

	@Size(min = 1, max = 5000, message = "deve ter entre 1 e 5000 caracteres")
	String description
) {
	public UpdateMemoryRequest {
		title = title != null ? title.trim() : null;
		description = description != null ? description.trim() : null;
	}
}
