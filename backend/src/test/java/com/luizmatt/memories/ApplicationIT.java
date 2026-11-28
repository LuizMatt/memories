package com.luizmatt.memories;

import com.luizmatt.memories.common.config.JpaConfig;
import com.luizmatt.memories.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationIT extends IntegrationTestBase {

	@Autowired
	private ApplicationContext applicationContext;

	@Test
	void shouldApplyFlywayV1MigrationAndCreateTablesAndIndexes() {
		Integer appliedV1Count = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = true",
			Integer.class
		);
		assertThat(appliedV1Count).isEqualTo(1);

		String memoryTable = jdbcTemplate.queryForObject("SELECT to_regclass('public.memory')::text", String.class);
		String commentTable = jdbcTemplate.queryForObject("SELECT to_regclass('public.memory_comment')::text", String.class);
		String memoryCreatedAtIdx = jdbcTemplate.queryForObject("SELECT to_regclass('public.idx_memory_created_at')::text", String.class);
		String commentMemoryCreatedIdx = jdbcTemplate.queryForObject("SELECT to_regclass('public.idx_memory_comment_memory_created')::text", String.class);

		assertThat(memoryTable).isEqualTo("memory");
		assertThat(commentTable).isEqualTo("memory_comment");
		assertThat(memoryCreatedAtIdx).isEqualTo("idx_memory_created_at");
		assertThat(commentMemoryCreatedIdx).isEqualTo("idx_memory_comment_memory_created");
	}

	@Test
	void shouldRegisterJpaAuditingConfiguration() {
		assertThat(applicationContext.getBean(JpaConfig.class)).isNotNull();
	}

	@Test
	void shouldReturnUpOnActuatorHealth() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void shouldReturnUpOnLivenessAndReadinessProbes() throws Exception {
		mockMvc.perform(get("/actuator/health/liveness"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"));

		mockMvc.perform(get("/actuator/health/readiness"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"));
	}

}
