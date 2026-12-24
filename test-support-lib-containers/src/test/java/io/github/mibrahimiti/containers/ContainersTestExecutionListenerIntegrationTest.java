package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.EnumSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.listeners.ContainersTestExecutionListener;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Containers declared on a class live until that class ends, also when a {@code @Nested} class ends before it.
 */
class ContainersTestExecutionListenerIntegrationTest {
  private static TestContext contextFor(Class<?> testClass) {
    TestContext testContext = mock(TestContext.class);
    doReturn(testClass).when(testContext).getTestClass();
    return testContext;
  }

  @Test
  void shouldKeepClassLevelContainersUntilTheOutermostClassEnds() {
    TestContext outerClass = contextFor(ClassLevel.class);
    TestContext nestedClass = contextFor(ClassLevel.NestedClass.class);
    ContainersTestExecutionListener listener = new ContainersTestExecutionListener();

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
  void shouldNotTouchContainersForASpringTestClassWithoutThem() {
    TestContext classWithoutContainers = contextFor(WithoutContainers.class);
    ContainersTestExecutionListener listener = new ContainersTestExecutionListener();
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));

    listener.beforeTestClass(classWithoutContainers);
    listener.beforeTestMethod(classWithoutContainers);
    listener.afterTestMethod(classWithoutContainers);
    listener.afterTestClass(classWithoutContainers);

    assertTrue(ContainerRegistry.getWireMock().isRunning());
    verify(classWithoutContainers, never()).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
  }

  @AfterEach
  void stopContainers() {
    RunningContainers.stopAll();
  }

  @EnableWireMock
  static class ClassLevel {
    @Nested
    class NestedClass {
    }
  }

  static class WithoutContainers {
  }
}
