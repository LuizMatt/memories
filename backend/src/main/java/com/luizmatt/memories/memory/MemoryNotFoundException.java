package com.luizmatt.memories.memory;

import com.luizmatt.memories.common.exception.ResourceNotFoundException;

import java.util.UUID;

public class MemoryNotFoundException extends ResourceNotFoundException {

	public MemoryNotFoundException(UUID id) {
		super("Memória não encontrada com o ID: " + id);
	}
}
