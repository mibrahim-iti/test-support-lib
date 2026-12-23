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

import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.internal.registry.RunningContainers;
import com.testing.containers.listeners.SelectiveContainersListener;
import com.testing.containers.registry.ContainerRegistry;

/**
 * Containers declared on a class live until that class ends, also when a {@code @Nested} class ends before it.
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

  @AfterEach
  void stopContainers() {
    RunningContainers.stopAll();
  }

  @EnableWireMockOnlyTest
  static class ClassLevel {
    @Nested
    class NestedClass {
    }
  }
}
