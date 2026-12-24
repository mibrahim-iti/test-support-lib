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
import org.testcontainers.mysql.MySQLContainer;

import io.github.mibrahimiti.containers.annotations.database.EnableMySql;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.ContainerProperties;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The driver of MySQL connects to the container with the address the library announces, without any option in the URL.
 */
@EnableMySql
class MySqlContainerIntegrationTest {
  @Test
  void shouldAnnounceTheDataSource() {
    MySQLContainer mysql = ContainerRegistry.getMySql();

    Map<String, String> expected = Map.of("spring.datasource.url", mysql.getJdbcUrl(),
        "spring.datasource.username", mysql.getUsername(),
        "spring.datasource.password", mysql.getPassword());
    assertEquals(expected, ContainerProperties.of(ContainerType.MYSQL));
  }

  @Test
  void shouldStoreAndReadARow() throws SQLException {
    MySQLContainer mysql = ContainerRegistry.getMySql();

    try (Connection connection = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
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
