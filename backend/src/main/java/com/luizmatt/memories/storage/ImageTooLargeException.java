package com.luizmatt.memories.storage;

public class ImageTooLargeException extends RuntimeException {

	public ImageTooLargeException(long maxBytes) {
		super("A imagem excede o tamanho máximo permitido de " + (maxBytes / (1024 * 1024)) + " MB.");
	}
}
