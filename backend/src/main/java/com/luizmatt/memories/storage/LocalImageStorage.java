package com.luizmatt.memories.storage;

import com.luizmatt.memories.storage.ImageValidator.DetectedImageType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class LocalImageStorage implements ImageStorage {

	private static final Logger log = LoggerFactory.getLogger(LocalImageStorage.class);
	private static final Pattern VALID_KEY_PATTERN = Pattern.compile(
		"^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)$"
	);

	private final Path baseDir;
	private final ImageValidator imageValidator;

	public LocalImageStorage(StorageProperties properties, ImageValidator imageValidator) {
		this.baseDir = properties.localPath().toAbsolutePath().normalize();
		this.imageValidator = imageValidator;
		try {
			Files.createDirectories(this.baseDir);
		} catch (IOException ex) {
			throw new UncheckedIOException("Não foi possível criar o diretório de storage: " + this.baseDir, ex);
		}
	}

	@Override
	public String store(MultipartFile file) {
		DetectedImageType detectedType = imageValidator.validateAndDetect(file);
		String key = UUID.randomUUID() + "." + detectedType.extension();
		Path target = resolveSafePath(key);

		try (InputStream in = file.getInputStream()) {
			Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
			return key;
		} catch (IOException ex) {
			throw new UncheckedIOException("Falha ao gravar imagem no disco: " + key, ex);
		}
	}

	@Override
	public Resource load(String key) {
		Path target = resolveSafePath(key);
		if (!Files.isRegularFile(target)) {
			throw new ImageNotFoundException(key);
		}
		return new PathResource(target);
	}

	@Override
	public void delete(String key) {
		if (key == null || !VALID_KEY_PATTERN.matcher(key).matches()) {
			return;
		}
		Path target = baseDir.resolve(key).normalize();
		if (!target.startsWith(baseDir)) {
			return;
		}
		try {
			Files.deleteIfExists(target);
		} catch (IOException ex) {
			log.warn("Falha ao remover arquivo de imagem '{}': {}", key, ex.getMessage());
		}
	}

	private Path resolveSafePath(String key) {
		if (key == null || !VALID_KEY_PATTERN.matcher(key).matches()) {
			throw new ImageNotFoundException(String.valueOf(key));
		}
		Path resolved = baseDir.resolve(key).normalize();
		if (!resolved.startsWith(baseDir)) {
			throw new ImageNotFoundException(key);
		}
		return resolved;
	}
}
