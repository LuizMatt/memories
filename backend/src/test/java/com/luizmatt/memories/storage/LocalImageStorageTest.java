package com.luizmatt.memories.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalImageStorageTest {

	private static final byte[] VALID_JPEG = new byte[]{
		(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x01, 0x02, 0x03
	};

	@TempDir
	Path tempDir;

	private Path uploadsDir;
	private LocalImageStorage storage;

	@BeforeEach
	void setUp() {
		uploadsDir = tempDir.resolve("nested/uploads");
		StorageProperties properties = new StorageProperties(uploadsDir, DataSize.ofMegabytes(5));
		ImageValidator validator = new ImageValidator(properties);
		storage = new LocalImageStorage(properties, validator);
	}

	@Test
	void shouldCreateBaseDirectoryOnStartupIfItDoesNotExist() {
		assertThat(Files.isDirectory(uploadsDir)).isTrue();
	}

	@Test
	void shouldStoreAndLoadValidImageWithGeneratedUuidKey() throws IOException {
		MockMultipartFile file = new MockMultipartFile("image", "original.png", "image/png", VALID_JPEG);

		String key = storage.store(file);

		assertThat(key).matches("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.jpg$");
		assertThat(Files.isRegularFile(uploadsDir.resolve(key))).isTrue();

		Resource loaded = storage.load(key);
		assertThat(loaded.exists()).isTrue();
		assertThat(loaded.getContentAsByteArray()).isEqualTo(VALID_JPEG);
	}

	@Test
	void shouldDeleteExistingFileAndBeIdempotentWhenFileDoesNotExist() {
		MockMultipartFile file = new MockMultipartFile("image", "photo.jpg", "image/jpeg", VALID_JPEG);
		String key = storage.store(file);

		storage.delete(key);
		assertThat(Files.exists(uploadsDir.resolve(key))).isFalse();

		assertThatCode(() -> storage.delete(key)).doesNotThrowAnyException();
		assertThatCode(() -> storage.delete("01950000-0000-7000-8000-000000000000.jpg")).doesNotThrowAnyException();
	}

	@Test
	void shouldThrowImageNotFoundExceptionWhenLoadingValidKeyThatDoesNotExistOnDisk() {
		String missingKey = "01950000-0000-7000-8000-000000000404.jpg";

		assertThatThrownBy(() -> storage.load(missingKey))
			.isInstanceOf(ImageNotFoundException.class);
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"../secret.jpg",
		"..\\secret.jpg",
		"../../etc/passwd",
		"placeholder.jpg",
		"01950000-0000-7000-8000-000000000001.gif",
		"01950000-0000-7000-8000-000000000001.jpg/../../secret",
		""
	})
	void shouldBlockPathTraversalAndInvalidKeyFormatsOnLoad(String maliciousKey) {
		assertThatThrownBy(() -> storage.load(maliciousKey))
			.isInstanceOf(ImageNotFoundException.class);
	}
}
