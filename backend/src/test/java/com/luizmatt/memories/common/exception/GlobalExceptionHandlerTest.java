package com.luizmatt.memories.common.exception;

import com.luizmatt.memories.common.web.PageResponse;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new DummyController())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	void shouldConvertSpringPageToPageResponse() {
		Page<String> springPage = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 5);

		PageResponse<String> response = PageResponse.from(springPage);

		assertThat(response.content()).containsExactly("a", "b");
		assertThat(response.page()).isEqualTo(1);
		assertThat(response.size()).isEqualTo(2);
		assertThat(response.totalElements()).isEqualTo(5L);
		assertThat(response.totalPages()).isEqualTo(3);
	}

	@Test
	void shouldReturn400ValidationErrorWithFieldErrorsWhenBeanValidationFails() throws Exception {
		mockMvc.perform(post("/test/validate")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:validation-error"))
			.andExpect(jsonPath("$.title").value("Dados inválidos"))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.instance").value("/test/validate"))
			.andExpect(jsonPath("$.errors[0].field").value("name"))
			.andExpect(jsonPath("$.errors[0].message").isNotEmpty());
	}

	@Test
	void shouldReturn400InvalidParameterWhenUuidPathVariableIsMalformed() throws Exception {
		mockMvc.perform(get("/test/items/not-a-uuid"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:invalid-parameter"))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.instance").value("/test/items/not-a-uuid"));
	}

	@Test
	void shouldReturn400InvalidParameterWhenInvalidParameterExceptionIsThrown() throws Exception {
		mockMvc.perform(get("/test/invalid-param").param("size", "999"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:invalid-parameter"))
			.andExpect(jsonPath("$.detail").value("O tamanho máximo da página é 50."))
			.andExpect(jsonPath("$.instance").value("/test/invalid-param"));
	}

	@Test
	void shouldReturn400InvalidParameterWhenJsonBodyIsMalformed() throws Exception {
		mockMvc.perform(post("/test/validate")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{malformed"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:invalid-parameter"));
	}

	@Test
	void shouldReturn404NotFoundWhenResourceNotFoundExceptionIsThrown() throws Exception {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000001");

		mockMvc.perform(get("/test/items/" + id))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:not-found"))
			.andExpect(jsonPath("$.status").value(404))
			.andExpect(jsonPath("$.instance").value("/test/items/" + id));
	}

	@Test
	void shouldReturn400InvalidParameterWhenConstraintViolationExceptionIsThrown() throws Exception {
		mockMvc.perform(get("/test/constraint-violation"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:invalid-parameter"))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.instance").value("/test/constraint-violation"));
	}

	@Test
	void shouldReturn500WithoutExposingInternalExceptionMessage() throws Exception {
		mockMvc.perform(get("/test/boom"))
			.andExpect(status().isInternalServerError())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:memories:problem:internal-error"))
			.andExpect(jsonPath("$.status").value(500))
			.andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado. Tente novamente mais tarde."));
	}

	record DummyRequest(@NotBlank String name) {
	}

	@RestController
	static class DummyController {

		@PostMapping("/test/validate")
		String validate(@RequestBody @Valid DummyRequest request) {
			return request.name();
		}

		@GetMapping("/test/items/{id}")
		String find(@PathVariable UUID id) {
			throw new ResourceNotFoundException("Item não encontrado: " + id);
		}

		@GetMapping("/test/invalid-param")
		String invalidParam(@RequestParam int size) {
			throw new InvalidParameterException("O tamanho máximo da página é 50.");
		}

		@GetMapping("/test/constraint-violation")
		String constraintViolation() {
			throw new ConstraintViolationException("violação", Set.of());
		}

		@GetMapping("/test/boom")
		String boom() {
			throw new IllegalStateException("SELECT * FROM secret_table -- leaked sql");
		}
	}
}
