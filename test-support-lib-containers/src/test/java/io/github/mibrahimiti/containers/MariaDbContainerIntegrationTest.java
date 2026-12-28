package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.testcontainers.mariadb.MariaDBContainer;

import io.github.mibrahimiti.containers.annotations.database.EnableMariaDb;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.ContainerProperties;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The driver of MariaDB connects to the container with the address the library announces, without any option in the URL.
 */
@EnableMariaDb
class MariaDbContainerIntegrationTest {
  @Test
  void shouldAnnounceTheDataSource() {
    MariaDBContainer mariadb = ContainerRegistry.getMariaDb();

    Map<String, String> expected = Map.of("spring.datasource.url", mariadb.getJdbcUrl(),
        "spring.datasource.username", mariadb.getUsername(),
        "spring.datasource.password", mariadb.getPassword());
    assertEquals(expected, ContainerProperties.of(ContainerType.MARIADB));
  }

  @Test
  void shouldStoreAndReadARow() throws SQLException {
    MariaDBContainer mariadb = ContainerRegistry.getMariaDb();

    try (Connection connection = DriverManager.getConnection(mariadb.getJdbcUrl(), mariadb.getUsername(), mariadb.getPassword());
        Statement statement = connection.createStatement()) {
      statement.execute("create table greeting (id int primary key, content varchar(50))");
      statement.execute("insert into greeting (id, content) values (1, 'hello')");

      try (ResultSet result = statement.executeQuery("select content from greeting where id = 1")) {
        assertTrue(result.next());
        assertEquals("hello", result.getString("content"));
      }
    }
  }
}
