package com.luizmatt.memories.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface ImageStorage {

	String store(MultipartFile file);

	Resource load(String key);

	void delete(String key);
}
