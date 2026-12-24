package com.example.consumer.jpa;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;

/**
 * The file {@code application-previous.yaml} sets another PostgreSQL version than {@code application.yaml}. This test activates its profile, with the
 * imports of Spring Boot 3.5.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnablePostgres
@ActiveProfiles("previous")
class ProfilePostgresIntegrationTest {
  @Autowired
  private DataSource dataSource;

  @Test
  void shouldRunTheVersionOfTheProfile() throws SQLException {
    try (Connection connection = dataSource.getConnection()) {
      assertTrue(connection.getMetaData().getDatabaseProductVersion().startsWith("16.9"), connection.getMetaData().getDatabaseProductVersion());
    }
  }
}
