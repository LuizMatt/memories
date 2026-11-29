package com.luizmatt.memories.memory;

import com.luizmatt.memories.common.exception.InvalidParameterException;
import com.luizmatt.memories.common.web.PageResponse;
import com.luizmatt.memories.memory.dto.CreateMemoryRequest;
import com.luizmatt.memories.memory.dto.MemoryResponse;
import com.luizmatt.memories.memory.dto.MemorySummaryResponse;
import com.luizmatt.memories.memory.dto.UpdateMemoryRequest;
import com.luizmatt.memories.storage.ImageStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemoryServiceTest {

	private static final String STORED_KEY = "01950000-0000-7000-8000-000000000111.jpg";
	private static final String OLD_KEY = "01950000-0000-7000-8000-000000000000.jpg";

	@Mock
	private MemoryRepository memoryRepository;

	@Mock
	private ImageStorage imageStorage;

	private MemoryService memoryService;

	@BeforeEach
	void setUp() {
		memoryService = new MemoryService(memoryRepository, new MemoryMapper(), imageStorage);
	}

	@AfterEach
	void tearDown() {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.clearSynchronization();
		}
	}

	@Test
	void shouldStoreImageAndCreateMemory() {
		UUID generatedId = UUID.fromString("01950000-0000-7000-8000-000000000001");
		Instant now = Instant.parse("2026-11-28T15:00:00Z");
		MockMultipartFile image = new MockMultipartFile("image", "photo.jpg", "image/jpeg", new byte[]{1, 2, 3});

		when(imageStorage.store(image)).thenReturn(STORED_KEY);
		when(memoryRepository.saveAndFlush(any(Memory.class))).thenAnswer(invocation -> {
			Memory saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", generatedId);
			ReflectionTestUtils.setField(saved, "createdAt", now);
			ReflectionTestUtils.setField(saved, "updatedAt", now);
			return saved;
		});

		MemoryResponse response = memoryService.create(
			new CreateMemoryRequest("Viagem", "Fim de semana na serra"),
			image
		);

		assertThat(response.id()).isEqualTo(generatedId);
		assertThat(response.title()).isEqualTo("Viagem");
		assertThat(response.description()).isEqualTo("Fim de semana na serra");
		assertThat(response.imageUrl()).isEqualTo("/api/v1/files/" + STORED_KEY);
		verify(imageStorage, never()).delete(any());
	}

	@Test
	void shouldDeleteStoredImageAsCompensationWhenDatabaseSaveFailsOnCreate() {
		MockMultipartFile image = new MockMultipartFile("image", "photo.jpg", "image/jpeg", new byte[]{1, 2, 3});
		when(imageStorage.store(image)).thenReturn(STORED_KEY);
		when(memoryRepository.saveAndFlush(any(Memory.class)))
			.thenThrow(new DataIntegrityViolationException("Simulated DB failure"));

		assertThatThrownBy(() -> memoryService.create(new CreateMemoryRequest("Viagem", "Serra"), image))
			.isInstanceOf(DataIntegrityViolationException.class);

		verify(imageStorage).delete(STORED_KEY);
	}

	@Test
	void shouldUpdateImageAndDeleteOldImageOnlyAfterTransactionCommit() {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000010");
		Memory existing = buildPersistedMemory(id, "Título", "Descrição", OLD_KEY);
		MockMultipartFile newImage = new MockMultipartFile("image", "new.jpg", "image/jpeg", new byte[]{4, 5, 6});

		when(memoryRepository.findById(id)).thenReturn(Optional.of(existing));
		when(imageStorage.store(newImage)).thenReturn(STORED_KEY);
		when(memoryRepository.saveAndFlush(existing)).thenReturn(existing);

		TransactionSynchronizationManager.initSynchronization();

		MemoryResponse response = memoryService.updateImage(id, newImage);

		assertThat(response.imageUrl()).isEqualTo("/api/v1/files/" + STORED_KEY);
		verify(imageStorage, never()).delete(OLD_KEY);

		TransactionSynchronizationManager.getSynchronizations()
			.forEach(TransactionSynchronization::afterCommit);

		verify(imageStorage).delete(OLD_KEY);
	}

	@Test
	void shouldThrowNotFoundBeforeStoringImageWhenUpdatingImageOfNonExistentMemory() {
		UUID missingId = UUID.fromString("01950000-0000-7000-8000-000000000404");
		MockMultipartFile newImage = new MockMultipartFile("image", "new.jpg", "image/jpeg", new byte[]{4, 5, 6});
		when(memoryRepository.findById(missingId)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> memoryService.updateImage(missingId, newImage))
			.isInstanceOf(MemoryNotFoundException.class);

		verify(imageStorage, never()).store(any());
	}

	@Test
	void shouldReturnMemoryWhenIdExists() {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000002");
		Memory existing = buildPersistedMemory(id, "Aniversário", "Festa surpresa", OLD_KEY);
		when(memoryRepository.findById(id)).thenReturn(Optional.of(existing));

		MemoryResponse response = memoryService.findById(id);

		assertThat(response.id()).isEqualTo(id);
		assertThat(response.title()).isEqualTo("Aniversário");
	}

	@Test
	void shouldThrowWhenMemoryDoesNotExistOnFindById() {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000404");
		when(memoryRepository.findById(id)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> memoryService.findById(id))
			.isInstanceOf(MemoryNotFoundException.class);
	}

	@Test
	void shouldReturnPagedMemoriesWithAllowedSort() {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000003");
		Memory memory = buildPersistedMemory(id, "Show", "Noite incrível", OLD_KEY);

		when(memoryRepository.findAll(any(Pageable.class)))
			.thenAnswer(inv -> new PageImpl<>(List.of(memory), inv.getArgument(0), 1));

		PageResponse<MemorySummaryResponse> page = memoryService.findAll(0, 12, "title,asc");

		ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
		verify(memoryRepository).findAll(pageableCaptor.capture());

		Pageable pageable = pageableCaptor.getValue();
		assertThat(pageable.getPageNumber()).isZero();
		assertThat(pageable.getPageSize()).isEqualTo(12);
		assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "title"));
		assertThat(page.content()).hasSize(1);
		assertThat(page.content().getFirst().title()).isEqualTo("Show");
	}

	@Test
	void shouldRejectInvalidPageOrOversizedPage() {
		assertThatThrownBy(() -> memoryService.findAll(-1, 12, "createdAt,desc"))
			.isInstanceOf(InvalidParameterException.class);

		assertThatThrownBy(() -> memoryService.findAll(0, 0, "createdAt,desc"))
			.isInstanceOf(InvalidParameterException.class);

		assertThatThrownBy(() -> memoryService.findAll(0, 51, "createdAt,desc"))
			.isInstanceOf(InvalidParameterException.class);
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "   ", "secretField,asc", "id,desc", "createdAt,invalidDir", "createdAt,desc,extra"})
	void shouldRejectInvalidSortPropertyOrFormat(String invalidSort) {
		assertThatThrownBy(() -> memoryService.findAll(0, 12, invalidSort))
			.isInstanceOf(InvalidParameterException.class);
	}

	@Test
	void shouldPartiallyUpdateMemoryAndFlushChanges() {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000004");
		Memory existing = buildPersistedMemory(id, "Antigo", "Descrição mantida", OLD_KEY);
		when(memoryRepository.findById(id)).thenReturn(Optional.of(existing));
		when(memoryRepository.saveAndFlush(existing)).thenReturn(existing);

		MemoryResponse updated = memoryService.update(id, new UpdateMemoryRequest("Novo título", null));

		assertThat(updated.title()).isEqualTo("Novo título");
		assertThat(updated.description()).isEqualTo("Descrição mantida");
		verify(memoryRepository).saveAndFlush(existing);
	}

	@Test
	void shouldPerformSafeNoOpUpdateWithoutFlushingWhenRequestHasNoChanges() {
		UUID id = UUID.fromString("01950000-0000-7000-8000-000000000005");
		Memory existing = buildPersistedMemory(id, "Mesmo título", "Mesma descrição", OLD_KEY);
		when(memoryRepository.findById(id)).thenReturn(Optional.of(existing));

		MemoryResponse response = memoryService.update(id, new UpdateMemoryRequest(null, null));

		assertThat(response.title()).isEqualTo("Mesmo título");
		verify(memoryRepository, never()).saveAndFlush(any());
	}

	@Test
	void shouldDeleteExistingMemoryScheduleImageDeletionAfterCommitAndThrowWhenMissing() {
		UUID existingId = UUID.fromString("01950000-0000-7000-8000-000000000006");
		UUID missingId = UUID.fromString("01950000-0000-7000-8000-000000000007");
		Memory existing = buildPersistedMemory(existingId, "Para apagar", "Desc", OLD_KEY);

		when(memoryRepository.findById(existingId)).thenReturn(Optional.of(existing));
		when(memoryRepository.findById(missingId)).thenReturn(Optional.empty());

		TransactionSynchronizationManager.initSynchronization();

		memoryService.delete(existingId);

		verify(memoryRepository).delete(existing);
		verify(imageStorage, never()).delete(OLD_KEY);

		TransactionSynchronizationManager.getSynchronizations()
			.forEach(TransactionSynchronization::afterCommit);

		verify(imageStorage).delete(OLD_KEY);

		assertThatThrownBy(() -> memoryService.delete(missingId))
			.isInstanceOf(MemoryNotFoundException.class);
	}

	private static Memory buildPersistedMemory(UUID id, String title, String description, String imageKey) {
		Instant now = Instant.parse("2026-11-28T15:00:00Z");
		Memory memory = new Memory(title, description, imageKey);
		ReflectionTestUtils.setField(memory, "id", id);
		ReflectionTestUtils.setField(memory, "createdAt", now);
		ReflectionTestUtils.setField(memory, "updatedAt", now);
		return memory;
	}
}
