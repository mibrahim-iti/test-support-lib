package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.testcontainers.containers.GenericContainer;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;

/**
 * Valkey speaks the Redis protocol, so Spring must find it under the Redis properties.
 */
@SpringBootTest
@EnableTestContainers({ContainerType.VALKEY})
class ValkeyContainerIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldPointSpringRedisPropertiesAtValkey() {
    GenericContainer<?> container = ContainerRegistry.get(ContainerType.VALKEY);

    assertEquals(container.getHost(), environment.getProperty("spring.data.redis.host"));
    assertEquals(container.getFirstMappedPort().toString(), environment.getProperty("spring.data.redis.port"));
  }

  @Test
  void shouldRunValkeyImage() {
    GenericContainer<?> container = ContainerRegistry.get(ContainerType.VALKEY);

    assertTrue(container.isRunning());
    assertTrue(container.getDockerImageName().contains("valkey"));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.REDIS));
  }
}
