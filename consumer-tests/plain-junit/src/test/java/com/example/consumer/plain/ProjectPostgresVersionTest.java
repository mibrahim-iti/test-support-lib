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
 * The file {@code test-support-lib.yml} sets the PostgreSQL version of this project.
 */
@EnablePostgres
class ProjectPostgresVersionTest {
  @Test
  void shouldRunTheVersionOfTheProject() throws SQLException {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();

    try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
      assertTrue(connection.getMetaData().getDatabaseProductVersion().startsWith("17.5"), connection.getMetaData().getDatabaseProductVersion());
    }
  }
}
