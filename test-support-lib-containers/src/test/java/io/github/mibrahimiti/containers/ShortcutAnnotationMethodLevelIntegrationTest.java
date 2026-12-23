package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableValkeyOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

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
