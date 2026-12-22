package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.testing.containers.annotations.EnableValkeyOnlyTest;
import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;

/**
 * A shortcut annotation on a test method starts its container for that method only. Two of them start both containers.
 */
class ShortcutAnnotationMethodLevelIntegrationTest {
  @Test
  void shouldNotHaveContainerInMethodWithoutAnnotation() {
    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
  }

  @Test
  @EnableWireMockOnlyTest
  void shouldStartContainerForAnnotatedMethod() {
    assertTrue(ContainerRegistry.getWireMock().isRunning());
  }

  @Test
  @EnableValkeyOnlyTest
  @EnableWireMockOnlyTest
  void shouldStartTheContainersOfTwoShortcutAnnotations() {
    assertTrue(ContainerRegistry.get(ContainerType.VALKEY).isRunning());
    assertTrue(ContainerRegistry.getWireMock().isRunning());
  }
}
