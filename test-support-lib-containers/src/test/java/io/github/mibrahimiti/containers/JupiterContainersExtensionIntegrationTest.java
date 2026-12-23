package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;

import io.github.mibrahimiti.containers.annotations.EnableValkeyOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Containers declared on a class live until that class ends. A {@code @Nested} class that ends before it leaves them running.
 */
class JupiterContainersExtensionIntegrationTest {
  private static ExtensionContext contextFor(Class<?> testClass) {
    ExtensionContext extensionContext = mock(ExtensionContext.class);
    doReturn(testClass).when(extensionContext).getRequiredTestClass();
    return extensionContext;
  }

  @Test
  void shouldKeepContainersUntilTheOutermostClassEnds() {
    JupiterContainersExtension extension = new JupiterContainersExtension();

    extension.beforeAll(contextFor(ClassLevel.class));
    extension.beforeAll(contextFor(ClassLevel.NestedWithValkey.class));
    assertTrue(ContainerRegistry.get(ContainerType.VALKEY).isRunning());

    extension.afterAll(contextFor(ClassLevel.NestedWithValkey.class));
    assertTrue(ContainerRegistry.getWireMock().isRunning());
    assertTrue(ContainerRegistry.get(ContainerType.VALKEY).isRunning());

    extension.afterAll(contextFor(ClassLevel.class));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.VALKEY));
  }

  @Test
  void shouldStopTheContainersOfANestedClassWhenNoClassAroundItHasContainers() {
    JupiterContainersExtension extension = new JupiterContainersExtension();

    extension.beforeAll(contextFor(NoContainers.NestedWithValkey.class));
    assertTrue(ContainerRegistry.get(ContainerType.VALKEY).isRunning());

    extension.afterAll(contextFor(NoContainers.NestedWithValkey.class));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.VALKEY));
  }

  @AfterEach
  void stopContainers() {
    RunningContainers.stopAll();
  }

  @EnableWireMockOnlyTest
  static class ClassLevel {
    @Nested
    @EnableValkeyOnlyTest
    class NestedWithValkey {
    }
  }

  static class NoContainers {
    @Nested
    @EnableValkeyOnlyTest
    class NestedWithValkey {
    }
  }
}
