package com.example.consumer.gradle;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;

/**
 * The library needs Testcontainers 2, and each project says which JUnit it means to run on. This test fails when the build selects something else.
 */
class SelectedVersionsTest {
  /**
   * The name of the jar a class was loaded from, which carries the version.
   */
  private static String jarOf(Class<?> type) {
    return type.getProtectionDomain().getCodeSource().getLocation().getPath();
  }

  @Test
  void shouldRunOnTheJUnitOfTheProject() {
    assertTrue(jarOf(Test.class).contains("junit-jupiter-api-%s.".formatted(System.getProperty("expect.junit"))), jarOf(Test.class));
  }

  @Test
  void shouldRunOnTestcontainers2() {
    assertTrue(jarOf(GenericContainer.class).contains("testcontainers-2."), jarOf(GenericContainer.class));
  }
}
