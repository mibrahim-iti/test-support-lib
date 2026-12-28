package io.github.mibrahimiti.containers.internal.services;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Remembers the Spring test classes whose application context stayed in Spring's cache because their containers were kept. When a kept container is
 * replaced, the contexts that were built with it hold an address that no longer exists and are discarded.
 */
public final class KeptApplicationContexts {
  // The test classes that have ended, each with the container types that ran for it
  private static final Map<TestContext, Set<ContainerType>> containerTypesByTestClass = new LinkedHashMap<>();

  private KeptApplicationContexts() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Discards the application context of every remembered test class that ran with one of the given container types.
   */
  public static void discard(Set<ContainerType> replacedContainerTypes) {
    Assert.notNull(replacedContainerTypes, "replacedContainerTypes must not be null");

    containerTypesByTestClass.entrySet().removeIf(testClass -> {
      if (Collections.disjoint(testClass.getValue(), replacedContainerTypes)) {
        return false;
      }
      testClass.getKey().markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
      return true;
    });
  }

  public static void remember(TestContext testContext, Set<ContainerType> containerTypes) {
    Assert.notNull(testContext, "testContext must not be null");
    Assert.notNull(containerTypes, "containerTypes must not be null");

    containerTypesByTestClass.put(testContext, Set.copyOf(containerTypes));
  }
}
