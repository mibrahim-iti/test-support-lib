package com.testing.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;

/**
 * The library needs JUnit 6 and Testcontainers 2. Spring Boot 3.5 manages older versions, so the build of this project has to select the newer ones; this
 * test fails when that selection is lost, for example after a change to the dependency management.
 */
class ManagedVersionsTest {
  /**
   * The name of the jar a class was loaded from, which carries the version.
   */
  private static String jarOf(Class<?> type) {
    return type.getProtectionDomain().getCodeSource().getLocation().getPath();
  }

  @Test
  void shouldRunOnJUnit6() {
    assertTrue(jarOf(Test.class).contains("junit-jupiter-api-6."), jarOf(Test.class));
  }

  @Test
  void shouldRunOnTestcontainers2() {
    assertTrue(jarOf(GenericContainer.class).contains("testcontainers-2."), jarOf(GenericContainer.class));
  }
}
