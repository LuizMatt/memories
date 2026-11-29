package com.luizmatt.memories.storage;

import com.luizmatt.memories.common.exception.ResourceNotFoundException;

public class ImageNotFoundException extends ResourceNotFoundException {

	public ImageNotFoundException(String key) {
		super("Imagem não encontrada: " + key);
	}
}
