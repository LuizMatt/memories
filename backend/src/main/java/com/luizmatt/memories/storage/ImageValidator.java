package com.luizmatt.memories.storage;

import com.luizmatt.memories.common.exception.InvalidParameterException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Locale;

@Component
public class ImageValidator {

	private static final int HEADER_BYTES_LENGTH = 12;
	private static final MediaType MEDIA_TYPE_WEBP = MediaType.parseMediaType("image/webp");

	public enum DetectedImageType {
		JPEG("jpg", MediaType.IMAGE_JPEG),
		PNG("png", MediaType.IMAGE_PNG),
		WEBP("webp", MEDIA_TYPE_WEBP);

		private final String extension;
		private final MediaType mediaType;

		DetectedImageType(String extension, MediaType mediaType) {
			this.extension = extension;
			this.mediaType = mediaType;
		}

		public String extension() {
			return extension;
		}

		public MediaType mediaType() {
			return mediaType;
		}

		public static DetectedImageType fromKey(String key) {
			if (key == null) {
				throw new ImageNotFoundException("null");
			}
			String normalized = key.toLowerCase(Locale.ROOT);
			for (DetectedImageType type : values()) {
				if (normalized.endsWith("." + type.extension)) {
					return type;
				}
			}
			throw new ImageNotFoundException(key);
		}
	}

	private final StorageProperties storageProperties;

	public ImageValidator(StorageProperties storageProperties) {
		this.storageProperties = storageProperties;
	}

	public DetectedImageType validateAndDetect(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new InvalidParameterException("O arquivo de imagem é obrigatório e não pode estar vazio.");
		}

		long maxBytes = storageProperties.maxFileSize().toBytes();
		if (file.getSize() > maxBytes) {
			throw new ImageTooLargeException(maxBytes);
		}

		byte[] header = readHeaderBytes(file);
		if (isJpeg(header)) {
			return DetectedImageType.JPEG;
		}
		if (isPng(header)) {
			return DetectedImageType.PNG;
		}
		if (isWebp(header)) {
			return DetectedImageType.WEBP;
		}

		throw new UnsupportedImageTypeException();
	}

	private static byte[] readHeaderBytes(MultipartFile file) {
		try (InputStream in = file.getInputStream()) {
			return in.readNBytes(HEADER_BYTES_LENGTH);
		} catch (IOException ex) {
			throw new UncheckedIOException("Falha ao ler os bytes da imagem enviada.", ex);
		}
	}

	private static boolean isJpeg(byte[] h) {
		return h.length >= 3
			&& (h[0] & 0xFF) == 0xFF
			&& (h[1] & 0xFF) == 0xD8
			&& (h[2] & 0xFF) == 0xFF;
	}

	private static boolean isPng(byte[] h) {
		return h.length >= 8
			&& (h[0] & 0xFF) == 0x89
			&& h[1] == 0x50
			&& h[2] == 0x4E
			&& h[3] == 0x47
			&& h[4] == 0x0D
			&& h[5] == 0x0A
			&& h[6] == 0x1A
			&& h[7] == 0x0A;
	}

	private static boolean isWebp(byte[] h) {
		return h.length >= 12
			&& h[0] == 'R'
			&& h[1] == 'I'
			&& h[2] == 'F'
			&& h[3] == 'F'
			&& h[8] == 'W'
			&& h[9] == 'E'
			&& h[10] == 'B'
			&& h[11] == 'P';
	}
}
