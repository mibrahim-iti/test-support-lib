package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import io.github.mibrahimiti.containers.annotations.EnablePostgresOnlyTest;

/**
 * The data source of the application connects to the PostgreSQL container without any configuration in the service.
 */
@SpringBootTest
@EnablePostgresOnlyTest
class PostgresIntegrationTest {
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void shouldStoreAndReadARow() {
    jdbcTemplate.execute("create table greeting (id int primary key, content varchar(50))");
    jdbcTemplate.update("insert into greeting (id, content) values (?, ?)", 1, "hello");

    assertEquals("hello", jdbcTemplate.queryForObject("select content from greeting where id = ?", String.class, 1));
  }
}
