package com.luizmatt.memories.memory;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MemoryTest {

	@Test
	void shouldInitializeMemoryWithDefaultFavoriteFalse() {
		Memory memory = new Memory("Viagem", "Descrição da viagem", "placeholder.jpg");

		assertThat(memory.getTitle()).isEqualTo("Viagem");
		assertThat(memory.getDescription()).isEqualTo("Descrição da viagem");
		assertThat(memory.getImageKey()).isEqualTo("placeholder.jpg");
		assertThat(memory.isFavorite()).isFalse();
	}

	@Test
	void shouldUpdateOnlyNonNullFieldsAndReportWhetherAnythingChanged() {
		Memory memory = new Memory("Título original", "Descrição original", "placeholder.jpg");

		boolean changedTitleOnly = memory.updateText("Novo título", null);
		assertThat(changedTitleOnly).isTrue();
		assertThat(memory.getTitle()).isEqualTo("Novo título");
		assertThat(memory.getDescription()).isEqualTo("Descrição original");

		boolean noOpNulls = memory.updateText(null, null);
		assertThat(noOpNulls).isFalse();

		boolean noOpSameValues = memory.updateText("Novo título", "Descrição original");
		assertThat(noOpSameValues).isFalse();
	}

	@Test
	void shouldChangeImageKeyAndMarkFavorite() {
		Memory memory = new Memory("Título", "Descrição", "old.jpg");

		memory.changeImageKey("new.webp");
		memory.markFavorite(true);

		assertThat(memory.getImageKey()).isEqualTo("new.webp");
		assertThat(memory.isFavorite()).isTrue();
	}

	@Test
	void shouldImplementEqualsAndHashCodeByNonNullId() {
		UUID sameId = UUID.fromString("01950000-0000-7000-8000-000000000010");
		Memory m1 = new Memory("A", "Desc A", "a.jpg");
		Memory m2 = new Memory("B", "Desc B", "b.jpg");
		Memory transientMemory = new Memory("A", "Desc A", "a.jpg");

		assertThat(m1).isNotEqualTo(transientMemory);

		ReflectionTestUtils.setField(m1, "id", sameId);
		ReflectionTestUtils.setField(m2, "id", sameId);

		assertThat(m1).isEqualTo(m2);
		assertThat(m1.hashCode()).isEqualTo(m2.hashCode());
	}

	@Test
	void shouldFormatMemoryNotFoundExceptionMessageWithId() {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000099");

		MemoryNotFoundException ex = new MemoryNotFoundException(id);

		assertThat(ex.getMessage()).contains(id.toString());
	}
}
