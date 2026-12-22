package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;

/**
 * The annotation without container types is valid and starts nothing.
 */
@EnableTestContainers
class EmptyEnableTestContainersTest {
  @Test
  void shouldStartNoContainers() {
    for (ContainerType containerType : ContainerType.values()) {
      assertFalse(ContainerRegistry.isEnabled(containerType));
    }
  }
}
