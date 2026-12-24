package com.example.consumer.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The slice for Spring Data JPA against the PostgreSQL container, with the imports of Spring Boot 3.5. The slice would replace the data source with an embedded
 * database, so it is told not to; and the container is empty, so Hibernate creates the table.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnablePostgres
class GreetingRepositoryIntegrationTest {
  @Autowired
  private DataSource dataSource;
  @Autowired
  private GreetingRepository greetings;

  @Test
  void shouldConnectToTheContainerAndNotToAnEmbeddedDatabase() throws SQLException {
    try (Connection connection = dataSource.getConnection()) {
      assertEquals("PostgreSQL", connection.getMetaData().getDatabaseProductName());
      String portOfTheContainer = ":%d/".formatted(ContainerRegistry.getPostgres().getFirstMappedPort());
      assertTrue(connection.getMetaData().getURL().contains(portOfTheContainer), connection.getMetaData().getURL());
    }
  }

  @Test
  void shouldRunTheVersionOfTheProject() throws SQLException {
    try (Connection connection = dataSource.getConnection()) {
      assertTrue(connection.getMetaData().getDatabaseProductVersion().startsWith("17.5"), connection.getMetaData().getDatabaseProductVersion());
    }
  }

  @Test
  void shouldSaveAndFindAnEntity() {
    Greeting saved = greetings.saveAndFlush(new Greeting("hello"));

    assertTrue(greetings.findByContent("hello").isPresent());
    assertEquals(saved.getId(), greetings.findByContent("hello").get().getId());
  }
}
