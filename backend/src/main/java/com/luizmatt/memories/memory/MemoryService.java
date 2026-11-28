package com.luizmatt.memories.memory;

import com.luizmatt.memories.common.exception.InvalidParameterException;
import com.luizmatt.memories.common.web.PageResponse;
import com.luizmatt.memories.memory.dto.CreateMemoryRequest;
import com.luizmatt.memories.memory.dto.MemoryResponse;
import com.luizmatt.memories.memory.dto.MemorySummaryResponse;
import com.luizmatt.memories.memory.dto.UpdateMemoryRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class MemoryService {

	static final String PLACEHOLDER_IMAGE_KEY = "placeholder.jpg";
	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of("createdAt", "title");

	private final MemoryRepository memoryRepository;
	private final MemoryMapper memoryMapper;

	public MemoryService(MemoryRepository memoryRepository, MemoryMapper memoryMapper) {
		this.memoryRepository = memoryRepository;
		this.memoryMapper = memoryMapper;
	}

	@Transactional
	public MemoryResponse create(CreateMemoryRequest request) {
		Memory memory = new Memory(request.title(), request.description(), PLACEHOLDER_IMAGE_KEY);
		Memory saved = memoryRepository.save(memory);
		return memoryMapper.toResponse(saved);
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
	public void delete(UUID id) {
		Memory memory = findEntityById(id);
		memoryRepository.delete(memory);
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
