package com.example.consumer.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.testcontainers.containers.GenericContainer;

/**
 * Remembers the containers of the test classes. The class that runs second gets the container of the first one only when the containers are kept, so a
 * setting on the command line that Gradle does not hand to the tests fails it.
 */
final class SeenContainers {
  private static final Set<String> IDS = new HashSet<>();

  static void check(GenericContainer<?> container) {
    assertTrue(container.isRunning());
    boolean first = IDS.isEmpty();
    boolean seenBefore = !IDS.add(container.getContainerId());
    assertEquals(!first && Boolean.getBoolean("expect.kept"), seenBefore);
  }

  private SeenContainers() {
  }
}
