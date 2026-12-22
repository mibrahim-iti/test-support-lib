package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.services.DockerContainersManager;

class DockerContainersManagerTest {
  @Test
  void shouldRejectRedisTogetherWithValkeyBeforeStartingAnything() {
    Set<ContainerType> containerTypes = EnumSet.of(ContainerType.REDIS, ContainerType.VALKEY, ContainerType.POSTGRES);

    assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.init(containerTypes));

    for (ContainerType containerType : ContainerType.values()) {
      assertFalse(ContainerRegistry.isEnabled(containerType));
    }
  }
}
