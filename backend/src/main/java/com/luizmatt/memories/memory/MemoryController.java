package com.luizmatt.memories.memory;

import com.luizmatt.memories.common.web.PageResponse;
import com.luizmatt.memories.memory.dto.CreateMemoryRequest;
import com.luizmatt.memories.memory.dto.MemoryResponse;
import com.luizmatt.memories.memory.dto.MemorySummaryResponse;
import com.luizmatt.memories.memory.dto.UpdateMemoryRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/memories")
public class MemoryController {

	private final MemoryService memoryService;

	public MemoryController(MemoryService memoryService) {
		this.memoryService = memoryService;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<MemoryResponse> create(
		@Valid @ModelAttribute CreateMemoryRequest request,
		@RequestParam("image") MultipartFile image
	) {
		MemoryResponse created = memoryService.create(request, image);
		URI location = URI.create("/api/v1/memories/" + created.id());
		return ResponseEntity.created(location).body(created);
	}

	@GetMapping
	public PageResponse<MemorySummaryResponse> findAll(
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "12") int size,
		@RequestParam(defaultValue = "createdAt,desc") String sort
	) {
		return memoryService.findAll(page, size, sort);
	}

	@GetMapping("/{id}")
	public MemoryResponse findById(@PathVariable UUID id) {
		return memoryService.findById(id);
	}

	@PatchMapping("/{id}")
	public MemoryResponse update(
		@PathVariable UUID id,
		@RequestBody @Valid UpdateMemoryRequest request
	) {
		return memoryService.update(id, request);
	}

	@PutMapping(path = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public MemoryResponse updateImage(
		@PathVariable UUID id,
		@RequestParam("image") MultipartFile image
	) {
		return memoryService.updateImage(id, image);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable UUID id) {
		memoryService.delete(id);
		return ResponseEntity.noContent().build();
	}
}
