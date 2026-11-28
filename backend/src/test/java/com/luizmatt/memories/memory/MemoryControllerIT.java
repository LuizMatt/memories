package com.luizmatt.memories.memory;

import com.luizmatt.memories.memory.dto.CreateMemoryRequest;
import com.luizmatt.memories.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MemoryControllerIT extends IntegrationTestBase {

	@Autowired
	private JsonMapper jsonMapper;

	@Test
	void shouldCreateMemoryReturn201WithLocationAndPersistInDatabase() throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/memories")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "title": "  Viagem à praia  ",
					  "description": "  Melhor fim de semana do ano.  "
					}
					"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNotEmpty())
			.andExpect(jsonPath("$.title").value("Viagem à praia"))
			.andExpect(jsonPath("$.description").value("Melhor fim de semana do ano."))
			.andExpect(jsonPath("$.imageUrl").value("/api/v1/files/placeholder.jpg"))
			.andExpect(jsonPath("$.favorite").value(false))
			.andExpect(jsonPath("$.commentCount").value(0))
			.andExpect(jsonPath("$.createdAt").isNotEmpty())
			.andExpect(jsonPath("$.updatedAt").isNotEmpty())
			.andReturn();

		JsonNode body = jsonMapper.readTree(result.getResponse().getContentAsString());
		String id = body.get("id").asString();

		assertThat(result.getResponse().getHeader("Location"))
			.isEqualTo("/api/v1/memories/" + id);

		Integer count = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM memory WHERE id = ?::uuid",
			Integer.class,
			id
		);
		assertThat(count).isEqualTo(1);
	}

	@Test
	void shouldReturn400ProblemDetailWithFieldErrorsWhenCreatePayloadIsInvalid() throws Exception {
		mockMvc.perform(post("/api/v1/memories")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "title": "   ",
					  "description": ""
					}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:validation-error"))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.instance").value("/api/v1/memories"))
			.andExpect(jsonPath("$.errors.length()").value(2));

		String oversizedTitle = "A".repeat(121);
		mockMvc.perform(post("/api/v1/memories")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"" + oversizedTitle + "\",\"description\":\"ok\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.type").value("urn:memories:problem:validation-error"))
			.andExpect(jsonPath("$.errors[0].field").value("title"));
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
	void shouldDeleteMemoryReturn204AndReturn404WhenRepeated() throws Exception {
		String id = createMemoryViaApi("Memória temporária", "Será removida");

		mockMvc.perform(delete("/api/v1/memories/" + id))
			.andExpect(status().isNoContent())
			.andExpect(header().doesNotExist("Content-Type"));

		mockMvc.perform(delete("/api/v1/memories/" + id))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.type").value("urn:memories:problem:not-found"));
	}

	private String createMemoryViaApi(String title, String description) throws Exception {
		String payload = jsonMapper.writeValueAsString(new CreateMemoryRequest(title, description));
		MvcResult result = mockMvc.perform(post("/api/v1/memories")
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isCreated())
			.andReturn();

		return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asString();
	}
}
