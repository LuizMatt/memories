package com.luizmatt.memories.storage;

public class UnsupportedImageTypeException extends RuntimeException {

	public UnsupportedImageTypeException() {
		super("Formato de imagem não suportado. Envie um arquivo JPEG, PNG ou WebP válido.");
	}
}
