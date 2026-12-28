package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.testcontainers.mariadb.MariaDBContainer;

import io.github.mibrahimiti.containers.annotations.database.EnableMariaDb;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * An older MariaDB, which offers no encrypted connection. The newest driver asks for one unless the address of the library says otherwise.
 */
@EnableMariaDb(image = "mariadb:10.11.20")
class OlderMariaDbTest {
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
