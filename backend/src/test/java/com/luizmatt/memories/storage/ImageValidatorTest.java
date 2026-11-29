package com.luizmatt.memories.storage;

import com.luizmatt.memories.common.exception.InvalidParameterException;
import com.luizmatt.memories.storage.ImageValidator.DetectedImageType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageValidatorTest {

	private static final DataSize MAX_5_MB = DataSize.ofMegabytes(5);

	private ImageValidator imageValidator;

	@BeforeEach
	void setUp() {
		StorageProperties properties = new StorageProperties(Path.of("./uploads"), MAX_5_MB);
		imageValidator = new ImageValidator(properties);
	}

	@Test
	void shouldDetectValidJpegIgnoringClientFilenameAndContentType() {
		byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
		MockMultipartFile file = new MockMultipartFile("image", "disguised.png", "text/plain", jpegBytes);

		DetectedImageType detected = imageValidator.validateAndDetect(file);

		assertThat(detected).isEqualTo(DetectedImageType.JPEG);
		assertThat(detected.extension()).isEqualTo("jpg");
		assertThat(detected.mediaType()).isEqualTo(MediaType.IMAGE_JPEG);
	}

	@Test
	void shouldDetectValidPng() {
		byte[] pngBytes = new byte[]{
			(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
		};
		MockMultipartFile file = new MockMultipartFile("image", "photo.png", "image/png", pngBytes);

		DetectedImageType detected = imageValidator.validateAndDetect(file);

		assertThat(detected).isEqualTo(DetectedImageType.PNG);
		assertThat(detected.extension()).isEqualTo("png");
		assertThat(detected.mediaType()).isEqualTo(MediaType.IMAGE_PNG);
	}

	@Test
	void shouldDetectValidWebp() {
		byte[] webpBytes = new byte[]{
			'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '
		};
		MockMultipartFile file = new MockMultipartFile("image", "photo.webp", "image/webp", webpBytes);

		DetectedImageType detected = imageValidator.validateAndDetect(file);

		assertThat(detected).isEqualTo(DetectedImageType.WEBP);
		assertThat(detected.extension()).isEqualTo("webp");
		assertThat(detected.mediaType()).isEqualTo(MediaType.parseMediaType("image/webp"));
	}

	@Test
	void shouldRejectRiffFileThatIsNotWebp() {
		byte[] wavBytes = new byte[]{
			'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'A', 'V', 'E'
		};
		MockMultipartFile file = new MockMultipartFile("image", "audio.webp", "image/webp", wavBytes);

		assertThatThrownBy(() -> imageValidator.validateAndDetect(file))
			.isInstanceOf(UnsupportedImageTypeException.class);
	}

	@Test
	void shouldRejectFakeJpgContainingPlainTextOrExecutableHeader() {
		MockMultipartFile fakeJpg = new MockMultipartFile(
			"image",
			"malicious.jpg",
			"image/jpeg",
			"#!/bin/sh\nrm -rf /".getBytes(StandardCharsets.UTF_8)
		);

		assertThatThrownBy(() -> imageValidator.validateAndDetect(fakeJpg))
			.isInstanceOf(UnsupportedImageTypeException.class);
	}

	@Test
	void shouldRejectNullOrEmptyFileWithInvalidParameterException() {
		MockMultipartFile emptyFile = new MockMultipartFile("image", "empty.jpg", "image/jpeg", new byte[0]);

		assertThatThrownBy(() -> imageValidator.validateAndDetect(null))
			.isInstanceOf(InvalidParameterException.class);

		assertThatThrownBy(() -> imageValidator.validateAndDetect(emptyFile))
			.isInstanceOf(InvalidParameterException.class);
	}

	@Test
	void shouldRejectFileLargerThanMaxFileSize() {
		byte[] oversized = new byte[(int) MAX_5_MB.toBytes() + 1];
		oversized[0] = (byte) 0xFF;
		oversized[1] = (byte) 0xD8;
		oversized[2] = (byte) 0xFF;
		MockMultipartFile file = new MockMultipartFile("image", "huge.jpg", "image/jpeg", oversized);

		assertThatThrownBy(() -> imageValidator.validateAndDetect(file))
			.isInstanceOf(ImageTooLargeException.class);
	}
}
