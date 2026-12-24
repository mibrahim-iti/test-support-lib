package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * A shortcut annotation on a plain JUnit class starts its container for the whole class, without a Spring context.
 */
@EnableWireMock
class ShortcutAnnotationClassLevelIntegrationTest {
  @Test
  void shouldStartOnlyTheContainerOfTheShortcutAnnotation() {
    assertTrue(ContainerRegistry.getWireMock().isRunning());
    assertFalse(ContainerRegistry.isEnabled(ContainerType.POSTGRES));
  }
}
