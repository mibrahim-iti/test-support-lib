package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.testcontainers.mysql.MySQLContainer;

import io.github.mibrahimiti.containers.annotations.database.EnableMySql;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * MySQL without Spring: the test takes the address from the registry.
 */
@EnableMySql
class MySqlTest {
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
