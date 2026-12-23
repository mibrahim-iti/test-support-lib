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

/**
 * Valkey speaks the Redis protocol, so Spring must find it under the Redis properties.
 */
@SpringBootTest
@EnableTestContainers({ContainerType.VALKEY})
class ValkeyContainerIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldAnnounceValkeyUnderTheNamesOfSpringBoot2AsWell() {
    Map<String, String> properties = ContainerProperties.of(ContainerType.VALKEY);

    assertEquals(Set.of("spring.data.redis.host", "spring.data.redis.port", "spring.redis.host", "spring.redis.port"), properties.keySet());
    assertEquals(properties.get("spring.data.redis.host"), environment.getProperty("spring.redis.host"));
    assertEquals(properties.get("spring.data.redis.port"), environment.getProperty("spring.redis.port"));
  }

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
