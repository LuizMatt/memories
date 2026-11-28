package com.luizmatt.memories.memory;

import com.luizmatt.memories.memory.dto.CreateMemoryRequest;
import com.luizmatt.memories.memory.dto.MemoryResponse;
import com.luizmatt.memories.memory.dto.MemorySummaryResponse;
import com.luizmatt.memories.memory.dto.UpdateMemoryRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MemoryDtoAndMapperTest {

	private static ValidatorFactory validatorFactory;
	private static Validator validator;

	@BeforeAll
	static void setUpValidator() {
		validatorFactory = Validation.buildDefaultValidatorFactory();
		validator = validatorFactory.getValidator();
	}

	@AfterAll
	static void closeValidator() {
		validatorFactory.close();
	}

	@Test
	void shouldTrimCreateMemoryRequestAndRejectBlankOrOversizedFields() {
		CreateMemoryRequest trimmed = new CreateMemoryRequest("  Viagem  ", "  Praia  ");
		assertThat(trimmed.title()).isEqualTo("Viagem");
		assertThat(trimmed.description()).isEqualTo("Praia");
		assertThat(validator.validate(trimmed)).isEmpty();

		CreateMemoryRequest blankSpaces = new CreateMemoryRequest("   ", "ok");
		assertThat(validator.validate(blankSpaces)).isNotEmpty();

		CreateMemoryRequest tooLongTitle = new CreateMemoryRequest("a".repeat(121), "ok");
		assertThat(validator.validate(tooLongTitle)).isNotEmpty();
	}

	@Test
	void shouldAllowNullsInUpdateMemoryRequestButRejectWhitespaceOnlyFields() {
		UpdateMemoryRequest emptyPatch = new UpdateMemoryRequest(null, null);
		assertThat(validator.validate(emptyPatch)).isEmpty();

		UpdateMemoryRequest whitespaceTitle = new UpdateMemoryRequest("   ", null);
		assertThat(whitespaceTitle.title()).isEmpty();
		assertThat(validator.validate(whitespaceTitle)).hasSize(1);
	}

	@Test
	void shouldMapMemoryToResponseAndSummaryWithRelativeImageUrl() {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000042");
		Instant created = Instant.parse("2026-11-28T12:00:00Z");
		Instant updated = Instant.parse("2026-11-28T13:00:00Z");

		Memory memory = new Memory("Formatura", "Dia inesquecível", "placeholder.jpg");
		memory.markFavorite(true);
		ReflectionTestUtils.setField(memory, "id", id);
		ReflectionTestUtils.setField(memory, "createdAt", created);
		ReflectionTestUtils.setField(memory, "updatedAt", updated);

		MemoryMapper mapper = new MemoryMapper();

		MemoryResponse full = mapper.toResponse(memory);
		assertThat(full.id()).isEqualTo(id);
		assertThat(full.title()).isEqualTo("Formatura");
		assertThat(full.description()).isEqualTo("Dia inesquecível");
		assertThat(full.imageUrl()).isEqualTo("/api/v1/files/placeholder.jpg");
		assertThat(full.favorite()).isTrue();
		assertThat(full.commentCount()).isZero();
		assertThat(full.createdAt()).isEqualTo(created);
		assertThat(full.updatedAt()).isEqualTo(updated);

		MemorySummaryResponse summary = mapper.toSummaryResponse(memory, 3L);
		assertThat(summary.id()).isEqualTo(id);
		assertThat(summary.title()).isEqualTo("Formatura");
		assertThat(summary.imageUrl()).isEqualTo("/api/v1/files/placeholder.jpg");
		assertThat(summary.favorite()).isTrue();
		assertThat(summary.commentCount()).isEqualTo(3L);
		assertThat(summary.createdAt()).isEqualTo(created);
	}
}
