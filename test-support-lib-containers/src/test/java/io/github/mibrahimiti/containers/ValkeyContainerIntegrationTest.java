package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
  void shouldAnnounceValkeyUnderTheNamesOfSpringBoot() {
    assertEquals(Set.of("spring.data.redis.host", "spring.data.redis.port"), ContainerProperties.of(ContainerType.VALKEY).keySet());
  }

  @Test
  void shouldPointSpringRedisPropertiesAtValkey() {
    GenericContainer<?> container = ContainerRegistry.getValkey();

    assertEquals(container.getHost(), environment.getProperty("spring.data.redis.host"));
    assertEquals(container.getFirstMappedPort().toString(), environment.getProperty("spring.data.redis.port"));
  }

  @Test
  void shouldRunValkeyImage() {
    GenericContainer<?> container = ContainerRegistry.getValkey();

    assertTrue(container.isRunning());
    assertTrue(container.getDockerImageName().contains("valkey"));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.REDIS));
  }
}
