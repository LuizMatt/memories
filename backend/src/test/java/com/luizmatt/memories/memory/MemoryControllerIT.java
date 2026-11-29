package com.luizmatt.memories.memory;

import com.luizmatt.memories.storage.StorageProperties;
import com.luizmatt.memories.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MemoryControllerIT extends IntegrationTestBase {

	private static final byte[] VALID_JPEG = new byte[]{
		(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 'J', 'F', 'I', 'F'
	};
	private static final byte[] VALID_PNG = new byte[]{
		(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
	};

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private StorageProperties storageProperties;

	@Test
	void shouldCreateMemoryWithMultipartImageAndServeUploadedFile() throws Exception {
		MockMultipartFile image = new MockMultipartFile("image", "praia.jpg", "image/jpeg", VALID_JPEG);

		MvcResult result = mockMvc.perform(multipart("/api/v1/memories")
				.file(image)
				.param("title", "  Viagem à praia  ")
				.param("description", "  Melhor fim de semana do ano.  "))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNotEmpty())
			.andExpect(jsonPath("$.title").value("Viagem à praia"))
			.andExpect(jsonPath("$.description").value("Melhor fim de semana do ano."))
			.andExpect(jsonPath("$.favorite").value(false))
			.andExpect(jsonPath("$.commentCount").value(0))
			.andExpect(jsonPath("$.createdAt").isNotEmpty())
			.andExpect(jsonPath("$.updatedAt").isNotEmpty())
			.andReturn();

		JsonNode body = jsonMapper.readTree(result.getResponse().getContentAsString());
		String id = body.get("id").asString();
		String imageUrl = body.get("imageUrl").asString();

		assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/v1/memories/" + id);
		assertThat(imageUrl).matches("^/api/v1/files/[0-9a-f-]{36}\\.jpg$");

		mockMvc.perform(get(imageUrl))
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.IMAGE_JPEG))
			.andExpect(content().bytes(VALID_JPEG));
	}

	@Test
	void shouldReturn415ProblemDetailWhenUploadingFakeJpgWithInvalidMagicBytes() throws Exception {
		MockMultipartFile fakeJpg = new MockMultipartFile(
			"image",
			"fake.jpg",
			"image/jpeg",
			"not an image content".getBytes(StandardCharsets.UTF_8)
		);

		mockMvc.perform(multipart("/api/v1/memories")
				.file(fakeJpg)
				.param("title", "Título válido")
				.param("description", "Descrição válida"))
			.andExpect(status().isUnsupportedMediaType())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:unsupported-image-type"))
			.andExpect(jsonPath("$.status").value(415));
	}

	@Test
	void shouldReturn413ProblemDetailWhenUploadedImageExceeds5Mb() throws Exception {
		byte[] oversized = new byte[5 * 1024 * 1024 + 1];
		oversized[0] = (byte) 0xFF;
		oversized[1] = (byte) 0xD8;
		oversized[2] = (byte) 0xFF;
		MockMultipartFile hugeFile = new MockMultipartFile("image", "huge.jpg", "image/jpeg", oversized);

		mockMvc.perform(multipart("/api/v1/memories")
				.file(hugeFile)
				.param("title", "Título válido")
				.param("description", "Descrição válida"))
			.andExpect(status().isContentTooLarge())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:image-too-large"))
			.andExpect(jsonPath("$.status").value(413));
	}

	@Test
	void shouldReturn400ProblemDetailWithFieldErrorsWhenCreateFormFieldsAreInvalid() throws Exception {
		MockMultipartFile image = new MockMultipartFile("image", "ok.jpg", "image/jpeg", VALID_JPEG);

		mockMvc.perform(multipart("/api/v1/memories")
				.file(image)
				.param("title", "   ")
				.param("description", ""))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:validation-error"))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.instance").value("/api/v1/memories"))
			.andExpect(jsonPath("$.errors.length()").value(2));

		String oversizedTitle = "A".repeat(121);
		mockMvc.perform(multipart("/api/v1/memories")
				.file(image)
				.param("title", oversizedTitle)
				.param("description", "ok"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.type").value("urn:memories:problem:validation-error"))
			.andExpect(jsonPath("$.errors[0].field").value("title"));
	}

	@Test
	void shouldReplaceImageOnPutAndDeleteOldFileFromDiskAfterCommit() throws Exception {
		JsonNode created = createMemoryNodeViaApi("Viagem", "Descrição");
		String id = created.get("id").asString();
		String oldImageUrl = created.get("imageUrl").asString();
		String oldKey = oldImageUrl.substring("/api/v1/files/".length());
		Path oldFilePath = storageProperties.localPath().resolve(oldKey);

		assertThat(Files.exists(oldFilePath)).isTrue();

		MockMultipartFile newPng = new MockMultipartFile("image", "nova.png", "image/png", VALID_PNG);

		MvcResult updateResult = mockMvc.perform(multipart(HttpMethod.PUT, "/api/v1/memories/" + id + "/image")
				.file(newPng))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(id))
			.andReturn();

		String newImageUrl = jsonMapper.readTree(updateResult.getResponse().getContentAsString())
			.get("imageUrl").asString();
		String newKey = newImageUrl.substring("/api/v1/files/".length());
		Path newFilePath = storageProperties.localPath().resolve(newKey);

		assertThat(newKey).endsWith(".png").isNotEqualTo(oldKey);
		assertThat(Files.exists(newFilePath)).isTrue();
		assertThat(Files.exists(oldFilePath)).isFalse();
	}

	@Test
	void shouldListMemoriesPagedAndSorted() throws Exception {
		createMemoryViaApi("Beta", "Segunda");
		createMemoryViaApi("Alfa", "Primeira");

		mockMvc.perform(get("/api/v1/memories")
				.param("page", "0")
				.param("size", "10")
				.param("sort", "title,asc"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(10))
			.andExpect(jsonPath("$.totalElements").value(2))
			.andExpect(jsonPath("$.totalPages").value(1))
			.andExpect(jsonPath("$.content[0].title").value("Alfa"))
			.andExpect(jsonPath("$.content[1].title").value("Beta"));
	}

	@Test
	void shouldReturn400ProblemDetailWhenPaginationOrSortParametersAreInvalid() throws Exception {
		mockMvc.perform(get("/api/v1/memories").param("size", "100"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:invalid-parameter"));

		mockMvc.perform(get("/api/v1/memories").param("sort", "secretField,asc"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:invalid-parameter"));
	}

	@Test
	void shouldGetMemoryByIdAndReturn404Or400OnErrors() throws Exception {
		String id = createMemoryViaApi("Formatura", "Colação de grau");

		mockMvc.perform(get("/api/v1/memories/" + id))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(id))
			.andExpect(jsonPath("$.title").value("Formatura"))
			.andExpect(jsonPath("$.description").value("Colação de grau"));

		mockMvc.perform(get("/api/v1/memories/" + UUID.randomUUID()))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:not-found"));

		mockMvc.perform(get("/api/v1/memories/not-a-valid-uuid"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:invalid-parameter"));
	}

	@Test
	void shouldPatchMemoryPartiallySupportEmptyNoOpAndValidateErrors() throws Exception {
		String id = createMemoryViaApi("Título inicial", "Descrição inicial");

		mockMvc.perform(patch("/api/v1/memories/" + id)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"Título atualizado\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("Título atualizado"))
			.andExpect(jsonPath("$.description").value("Descrição inicial"));

		mockMvc.perform(patch("/api/v1/memories/" + id)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("Título atualizado"));

		mockMvc.perform(patch("/api/v1/memories/" + id)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"   \"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.type").value("urn:memories:problem:validation-error"));

		mockMvc.perform(patch("/api/v1/memories/" + UUID.randomUUID())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"Inexistente\"}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.type").value("urn:memories:problem:not-found"));
	}

	@Test
	void shouldDeleteMemoryRemoveImageFileFromDiskAndReturn404WhenRepeated() throws Exception {
		JsonNode created = createMemoryNodeViaApi("Memória temporária", "Será removida");
		String id = created.get("id").asString();
		String imageKey = created.get("imageUrl").asString().substring("/api/v1/files/".length());
		Path filePath = storageProperties.localPath().resolve(imageKey);

		assertThat(Files.exists(filePath)).isTrue();

		mockMvc.perform(delete("/api/v1/memories/" + id))
			.andExpect(status().isNoContent())
			.andExpect(header().doesNotExist("Content-Type"));

		assertThat(Files.exists(filePath)).isFalse();

		mockMvc.perform(delete("/api/v1/memories/" + id))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.type").value("urn:memories:problem:not-found"));
	}

	private String createMemoryViaApi(String title, String description) throws Exception {
		return createMemoryNodeViaApi(title, description).get("id").asString();
	}

	private JsonNode createMemoryNodeViaApi(String title, String description) throws Exception {
		MockMultipartFile image = new MockMultipartFile("image", "photo.jpg", "image/jpeg", VALID_JPEG);
		MvcResult result = mockMvc.perform(multipart("/api/v1/memories")
				.file(image)
				.param("title", title)
				.param("description", description))
			.andExpect(status().isCreated())
			.andReturn();

		return jsonMapper.readTree(result.getResponse().getContentAsString());
	}
}
