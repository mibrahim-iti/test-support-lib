package com.example.consumer.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;

/**
 * The data source of the application connects to the container without any configuration, in a project that Gradle builds.
 */
@SpringBootTest
@EnablePostgres
class PostgresIntegrationTest {
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void shouldAnswerAQuery() {
    assertEquals(1, jdbcTemplate.queryForObject("select 1", Integer.class));
  }
}
