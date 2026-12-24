package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Two shortcut annotations on a Spring test class start both containers, and the containers run for the {@code @Nested} classes as well. Whichever nested
 * class runs second fails if the first one stops them, or if it is handed properties of containers that have stopped.
 */
@SpringBootTest
@EnablePostgres
@EnableWireMock
class NestedClassesSpringIntegrationTest {
  @Autowired
  private Environment environment;

  private void assertSpringPointsAtTheRunningContainers() {
    assertEquals(ContainerRegistry.getPostgres().getJdbcUrl(), environment.getProperty("spring.datasource.url"));
    assertEquals(ContainerRegistry.getWireMock().getBaseUrl(), environment.getProperty("wiremock.server.base-url"));
  }

  @Test
  void shouldStartTheContainersOfBothShortcutAnnotations() {
    assertTrue(ContainerRegistry.getPostgres().isRunning());
    assertTrue(ContainerRegistry.getWireMock().isRunning());
    assertSpringPointsAtTheRunningContainers();
  }

  @Nested
  class FirstNested {
    @Test
    void shouldPointSpringAtTheContainersOfTheOuterClass() {
      assertSpringPointsAtTheRunningContainers();
    }
  }

  @Nested
  class SecondNested {
    @Test
    void shouldPointSpringAtTheContainersOfTheOuterClass() {
      assertSpringPointsAtTheRunningContainers();
    }
  }
}
