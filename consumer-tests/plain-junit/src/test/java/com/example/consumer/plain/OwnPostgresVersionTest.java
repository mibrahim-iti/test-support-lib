package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * One test that needs another version of PostgreSQL than the rest of the project, for example the one that runs in production.
 */
@EnablePostgres(image = "postgres:15.10-alpine")
class OwnPostgresVersionTest {
  @Test
  void shouldRunTheVersionOfTheAnnotation() throws SQLException {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();

    try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
      assertTrue(connection.getMetaData().getDatabaseProductVersion().startsWith("15.10"), connection.getMetaData().getDatabaseProductVersion());
    }
  }
}
