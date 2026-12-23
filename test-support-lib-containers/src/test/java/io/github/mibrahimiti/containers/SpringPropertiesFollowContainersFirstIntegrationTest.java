package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Together with {@link SpringPropertiesFollowContainersSecondIntegrationTest}: both classes ask for the same containers, each gets its own container, and each
 * must see its own container in the Spring properties. Whichever class runs second fails if it is handed the application context of the first one.
 */
@SpringBootTest
@EnableTestContainers({ContainerType.POSTGRES})
class SpringPropertiesFollowContainersFirstIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldPointSpringAtTheRunningContainer() {
    assertEquals(ContainerRegistry.getPostgres().getJdbcUrl(), environment.getProperty("spring.datasource.url"));
  }
}
