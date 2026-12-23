package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import io.github.mibrahimiti.containers.annotations.EnablePostgresOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableValkeyOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Two shortcut annotations start both containers. The tests are grouped in nested classes, which all use the containers of the outer class; one of them adds
 * a container of its own.
 */
@EnablePostgresOnlyTest
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/greeting")
class NestedClassesTest {
  private static void assertPostgresAnswers() throws SQLException {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();

    try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        Statement statement = connection.createStatement();
        ResultSet result = statement.executeQuery("select 1")) {
      assertTrue(result.next());
      assertEquals(1, result.getInt(1));
    }
  }

  @Nested
  class TheDatabase {
    @Test
    void shouldAnswerAQuery() throws SQLException {
      assertPostgresAnswers();
    }
  }

  @Nested
  class TheRemoteService {
    @Test
    void shouldAnswerTheStubbedPath() throws IOException, InterruptedException {
      HttpRequest request = HttpRequest.newBuilder(URI.create(ContainerRegistry.getWireMock().getBaseUrl() + "/api/greeting")).build();

      assertEquals(200, HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
    }
  }

  @Nested
  @EnableValkeyOnlyTest
  class WithACacheOfItsOwn {
    @Test
    void shouldRunItsContainerNextToTheOnesOfTheOuterClass() throws SQLException {
      assertTrue(ContainerRegistry.get(ContainerType.VALKEY).isRunning());
      assertPostgresAnswers();
    }
  }
}
