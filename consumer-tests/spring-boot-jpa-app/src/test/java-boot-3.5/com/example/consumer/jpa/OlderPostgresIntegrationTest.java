package com.example.consumer.jpa;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;

/**
 * The file {@code application.yaml} sets the PostgreSQL version of this service. This test names another one, with the imports of Spring Boot 3.5.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnablePostgres(image = "postgres:15.10-alpine")
class OlderPostgresIntegrationTest {
  @Autowired
  private DataSource dataSource;

  @Test
  void shouldRunTheVersionOfTheAnnotation() throws SQLException {
    try (Connection connection = dataSource.getConnection()) {
      assertTrue(connection.getMetaData().getDatabaseProductVersion().startsWith("15.10"), connection.getMetaData().getDatabaseProductVersion());
    }
  }
}
