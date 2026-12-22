package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;

@EnableTestContainers({ContainerType.REDIS})
class RedisContainerIntegrationTest {
  @Test
  void shouldRunRedisImage() {
    GenericContainer<?> container = ContainerRegistry.get(ContainerType.REDIS);

    assertTrue(container.isRunning());
    assertTrue(container.getDockerImageName().contains("redis"));
    assertFalse(container.getDockerImageName().contains("valkey"));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.VALKEY));
  }
}
