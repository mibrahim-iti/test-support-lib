package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableValkeyOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The containers of a plain JUnit class run for its {@code @Nested} classes as well, until the outer class ends. Whichever nested class runs second fails if
 * the first one stops them.
 */
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/outer", status = 204)
class NestedClassesJunitIntegrationTest {
  private static int statusOfOuterPath() {
    return new TestHttpClient().getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/outer");
  }

  @Test
  void shouldRunTheContainerForTheOuterClass() {
    assertEquals(204, statusOfOuterPath());
  }

  @Nested
  class FirstNested {
    @Test
    @WireMockConfig(path = "/api/outer", status = 503)
    void shouldLetAMethodOverrideThePathOfTheOuterClass() {
      assertEquals(503, statusOfOuterPath());
    }

    @Test
    void shouldUseTheContainerOfTheOuterClass() {
      assertEquals(204, statusOfOuterPath());
    }
  }

  @Nested
  class SecondNested {
    @Test
    void shouldUseTheContainerOfTheOuterClass() {
      assertEquals(204, statusOfOuterPath());
    }
  }

  @Nested
  @EnableValkeyOnlyTest
  class NestedWithItsOwnContainer {
    @Test
    void shouldAddItsContainerToTheOneOfTheOuterClass() {
      assertTrue(ContainerRegistry.get(ContainerType.VALKEY).isRunning());
      assertEquals(204, statusOfOuterPath());
    }
  }
}
