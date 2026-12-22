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

@SpringBootTest
@EnableTestContainers({ContainerType.REDIS})
class RedisContainerIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldPointSpringRedisPropertiesAtRedis() {
    GenericContainer<?> container = ContainerRegistry.get(ContainerType.REDIS);

    assertEquals(container.getHost(), environment.getProperty("spring.data.redis.host"));
    assertEquals(container.getFirstMappedPort().toString(), environment.getProperty("spring.data.redis.port"));
  }

  @Test
  void shouldRunRedisImage() {
    GenericContainer<?> container = ContainerRegistry.get(ContainerType.REDIS);

    assertTrue(container.isRunning());
    assertTrue(container.getDockerImageName().contains("redis"));
    assertFalse(container.getDockerImageName().contains("valkey"));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.VALKEY));
  }
}
