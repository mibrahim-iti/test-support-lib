package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.ContainerProperties;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

@SpringBootTest
@EnableTestContainers({ContainerType.REDIS})
class RedisContainerIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldAnnounceRedisUnderTheNamesOfSpringBoot2AsWell() {
    Map<String, String> properties = ContainerProperties.of(ContainerType.REDIS);

    assertEquals(Set.of("spring.data.redis.host", "spring.data.redis.port", "spring.redis.host", "spring.redis.port"), properties.keySet());
    assertEquals(properties.get("spring.data.redis.host"), environment.getProperty("spring.redis.host"));
    assertEquals(properties.get("spring.data.redis.port"), environment.getProperty("spring.redis.port"));
  }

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
