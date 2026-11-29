package com.luizmatt.memories;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MemoriesApplication {

	public static void main(String[] args) {
		SpringApplication.run(MemoriesApplication.class, args);
	}

}
