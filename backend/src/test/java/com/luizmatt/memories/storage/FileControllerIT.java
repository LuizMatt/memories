package com.luizmatt.memories.storage;

import com.luizmatt.memories.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FileControllerIT extends IntegrationTestBase {

	private static final byte[] PNG_BYTES = new byte[]{
		(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01, 0x02, 0x03, 0x04
	};

	@Autowired
	private ImageStorage imageStorage;

	@Test
	void shouldServeStoredImageWithExactBytesContentTypeAndSecurityCacheHeaders() throws Exception {
		MockMultipartFile file = new MockMultipartFile("image", "sample.png", "image/png", PNG_BYTES);
		String key = imageStorage.store(file);

		mockMvc.perform(get("/api/v1/files/" + key))
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.IMAGE_PNG))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable"))
			.andExpect(content().bytes(PNG_BYTES));
	}

	@Test
	void shouldReturn404ProblemDetailWhenKeyDoesNotExistOrHasInvalidFormat() throws Exception {
		mockMvc.perform(get("/api/v1/files/01950000-0000-7000-8000-000000000404.jpg"))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:not-found"))
			.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(get("/api/v1/files/invalid-key.exe"))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:not-found"))
			.andExpect(jsonPath("$.status").value(404));
	}
}
