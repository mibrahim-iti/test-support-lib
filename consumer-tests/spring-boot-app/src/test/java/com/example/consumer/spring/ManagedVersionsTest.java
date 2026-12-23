package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootVersion;
import org.testcontainers.containers.GenericContainer;

/**
 * The library needs Testcontainers 2 and leaves JUnit alone. Spring Boot 3.5 manages Testcontainers 1, so the build of this project has to select the newer
 * one; this test fails when that selection is lost, for example after a change to the dependency management, or when a run does not have the JUnit it is
 * meant to prove.
 */
class ManagedVersionsTest {
  /**
   * The name of the jar a class was loaded from, which carries the version.
   */
  private static String jarOf(Class<?> type) {
    return type.getProtectionDomain().getCodeSource().getLocation().getPath();
  }

  @Test
  void shouldRunOnTheJUnitOfSpringBoot() {
    String expected = SpringBootVersion.getVersion().startsWith("3.") ? "junit-jupiter-api-5." : "junit-jupiter-api-6.";
    assertTrue(jarOf(Test.class).contains(expected), jarOf(Test.class));
  }

  @Test
  void shouldRunOnTestcontainers2() {
    assertTrue(jarOf(GenericContainer.class).contains("testcontainers-2."), jarOf(GenericContainer.class));
  }
}
