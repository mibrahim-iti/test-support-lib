package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableValkeyOnlyTest;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Two test classes extend this one, so they ask for the same container. With {@code test-support-lib.keep-containers} they share it; without it each class
 * gets its own.
 * <p>
 * What the run expects comes from the system property {@code expect.kept} and not from the setting of the library, so a setting that does not arrive fails
 * the test. A run that keeps containers passes both: {@code -Dtest-support-lib.keep-containers=true -Dexpect.kept=true}.
 */
@EnableValkeyOnlyTest
abstract class SharedContainerCheck {
  // What the classes that ran so far have seen. They run in one JVM, in an order that is not fixed.
  private static final List<String> containerIds = new ArrayList<>();

  @Test
  void shouldShareTheContainerWithTheOtherClassOnlyWhenContainersAreKept() {
    containerIds.add(ContainerRegistry.get(ContainerType.VALKEY).getContainerId());
    if (containerIds.size() < 2) {
      // The class that runs first has nothing to compare with
      return;
    }

    assertEquals(Boolean.getBoolean("expect.kept"), containerIds.get(0).equals(containerIds.get(1)), "same container, as -Dexpect.kept says");
  }
}
