package com.luizmatt.memories.storage;

import com.luizmatt.memories.storage.ImageValidator.DetectedImageType;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/files")
public class FileController {

	private static final String CACHE_CONTROL_IMMUTABLE = "public, max-age=31536000, immutable";

	private final ImageStorage imageStorage;

	public FileController(ImageStorage imageStorage) {
		this.imageStorage = imageStorage;
	}

	@GetMapping("/{key}")
	public ResponseEntity<Resource> serveFile(@PathVariable String key) {
		Resource resource = imageStorage.load(key);
		DetectedImageType imageType = DetectedImageType.fromKey(key);

		return ResponseEntity.ok()
			.contentType(imageType.mediaType())
			.header("X-Content-Type-Options", "nosniff")
			.header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_IMMUTABLE)
			.body(resource);
	}
}
