package com.luizmatt.memories.memory;

import com.luizmatt.memories.common.exception.InvalidParameterException;
import com.luizmatt.memories.common.web.PageResponse;
import com.luizmatt.memories.memory.dto.CreateMemoryRequest;
import com.luizmatt.memories.memory.dto.MemoryResponse;
import com.luizmatt.memories.memory.dto.MemorySummaryResponse;
import com.luizmatt.memories.memory.dto.UpdateMemoryRequest;
import com.luizmatt.memories.storage.ImageStorage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class MemoryService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of("createdAt", "title");

	private final MemoryRepository memoryRepository;
	private final MemoryMapper memoryMapper;
	private final ImageStorage imageStorage;

	public MemoryService(
		MemoryRepository memoryRepository,
		MemoryMapper memoryMapper,
		ImageStorage imageStorage
	) {
		this.memoryRepository = memoryRepository;
		this.memoryMapper = memoryMapper;
		this.imageStorage = imageStorage;
	}

	@Transactional
	public MemoryResponse create(CreateMemoryRequest request, MultipartFile image) {
		String imageKey = imageStorage.store(image);
		try {
			Memory memory = new Memory(request.title(), request.description(), imageKey);
			Memory saved = memoryRepository.saveAndFlush(memory);
			return memoryMapper.toResponse(saved);
		} catch (RuntimeException ex) {
			imageStorage.delete(imageKey);
			throw ex;
		}
	}

	public PageResponse<MemorySummaryResponse> findAll(int page, int size, String sort) {
		validatePageAndSize(page, size);
		Sort parsedSort = parseSort(sort);

		Page<MemorySummaryResponse> resultPage = memoryRepository
			.findAll(PageRequest.of(page, size, parsedSort))
			.map(memoryMapper::toSummaryResponse);

		return PageResponse.from(resultPage);
	}

	public MemoryResponse findById(UUID id) {
		Memory memory = findEntityById(id);
		return memoryMapper.toResponse(memory);
	}

	@Transactional
	public MemoryResponse update(UUID id, UpdateMemoryRequest request) {
		Memory memory = findEntityById(id);
		if (memory.updateText(request.title(), request.description())) {
			memory = memoryRepository.saveAndFlush(memory);
		}
		return memoryMapper.toResponse(memory);
	}

	@Transactional
	public MemoryResponse updateImage(UUID id, MultipartFile image) {
		Memory memory = findEntityById(id);
		String oldImageKey = memory.getImageKey();
		String newImageKey = imageStorage.store(image);
		try {
			memory.changeImageKey(newImageKey);
			Memory saved = memoryRepository.saveAndFlush(memory);
			deleteAfterCommit(oldImageKey);
			return memoryMapper.toResponse(saved);
		} catch (RuntimeException ex) {
			imageStorage.delete(newImageKey);
			throw ex;
		}
	}

	@Transactional
	public void delete(UUID id) {
		Memory memory = findEntityById(id);
		String imageKey = memory.getImageKey();
		memoryRepository.delete(memory);
		deleteAfterCommit(imageKey);
	}

	private void deleteAfterCommit(String imageKey) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					imageStorage.delete(imageKey);
				}
			});
		} else {
			imageStorage.delete(imageKey);
		}
	}

	private Memory findEntityById(UUID id) {
		return memoryRepository.findById(id)
			.orElseThrow(() -> new MemoryNotFoundException(id));
	}

	private static void validatePageAndSize(int page, int size) {
		if (page < 0) {
			throw new InvalidParameterException("O parâmetro 'page' deve ser maior ou igual a 0.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new InvalidParameterException("O parâmetro 'size' deve estar entre 1 e " + MAX_PAGE_SIZE + ".");
		}
	}

	private static Sort parseSort(String sort) {
		if (sort == null || sort.isBlank()) {
			throw new InvalidParameterException("O parâmetro 'sort' não deve estar em branco.");
		}

		String[] parts = sort.split(",", -1);
		if (parts.length > 2) {
			throw new InvalidParameterException("Formato inválido para 'sort'. Use 'campo' ou 'campo,asc|desc'.");
		}

		String property = parts[0].trim();
		if (!ALLOWED_SORT_PROPERTIES.contains(property)) {
			throw new InvalidParameterException(
				"Propriedade de ordenação inválida: '" + property + "'. Valores permitidos: createdAt, title."
			);
		}

		Sort.Direction direction = Sort.Direction.ASC;
		if (parts.length == 2) {
			String rawDirection = parts[1].trim().toLowerCase(Locale.ROOT);
			direction = switch (rawDirection) {
				case "asc" -> Sort.Direction.ASC;
				case "desc" -> Sort.Direction.DESC;
				default -> throw new InvalidParameterException(
					"Direção de ordenação inválida: '" + parts[1] + "'. Use 'asc' ou 'desc'."
				);
			};
		}

		return Sort.by(direction, property);
	}
}
