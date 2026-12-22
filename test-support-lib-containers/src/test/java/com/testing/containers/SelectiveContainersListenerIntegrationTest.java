package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.listeners.SelectiveContainersListener;
import com.testing.containers.registry.ContainerRegistry;

/**
 * Containers declared on a test method live from just before that method until just after it. Containers declared on a class live until that class ends,
 * also when a {@code @Nested} class ends before it.
 */
class SelectiveContainersListenerIntegrationTest {
  private static TestContext contextFor(Class<?> testClass) {
    TestContext testContext = mock(TestContext.class);
    doReturn(testClass).when(testContext).getTestClass();
    return testContext;
  }

  @Test
  void shouldKeepClassLevelContainersUntilTheOutermostClassEnds() {
    TestContext outerClass = contextFor(ClassLevel.class);
    TestContext nestedClass = contextFor(ClassLevel.NestedClass.class);
    SelectiveContainersListener listener = new SelectiveContainersListener();

    listener.beforeTestClass(outerClass);
    listener.beforeTestClass(nestedClass);
    listener.afterTestClass(nestedClass);
    assertTrue(ContainerRegistry.getWireMock().isRunning());
    verify(nestedClass, never()).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);

    listener.afterTestClass(outerClass);
    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
    verify(nestedClass).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
    verify(outerClass).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
  }

  @Test
  void shouldStartAndStopMethodLevelContainersAroundTheTestMethod() throws NoSuchMethodException {
    TestContext testContext = mock(TestContext.class);
    doReturn(MethodLevel.class.getDeclaredMethod("methodWithContainers")).when(testContext).getTestMethod();
    SelectiveContainersListener listener = new SelectiveContainersListener();

    listener.beforeTestMethod(testContext);
    assertTrue(ContainerRegistry.get(ContainerType.WIREMOCK).isRunning());

    listener.afterTestMethod(testContext);
    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
  }

  @AfterEach
  void stopContainers() {
    ContainerRegistry.cleanup();
  }

  @EnableWireMockOnlyTest
  static class ClassLevel {
    @Nested
    class NestedClass {
    }
  }

  static class MethodLevel {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }
  }
}
