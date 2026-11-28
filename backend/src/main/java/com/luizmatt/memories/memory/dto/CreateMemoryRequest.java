package com.luizmatt.memories.memory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateMemoryRequest(
	@NotBlank(message = "não deve estar em branco")
	@Size(max = 120, message = "deve ter no máximo 120 caracteres")
	String title,

	@NotBlank(message = "não deve estar em branco")
	@Size(max = 5000, message = "deve ter no máximo 5000 caracteres")
	String description
) {
	public CreateMemoryRequest {
		title = title != null ? title.trim() : null;
		description = description != null ? description.trim() : null;
	}
}
