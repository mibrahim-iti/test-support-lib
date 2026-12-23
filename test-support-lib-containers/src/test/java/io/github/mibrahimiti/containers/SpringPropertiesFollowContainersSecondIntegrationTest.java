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
 * See {@link SpringPropertiesFollowContainersFirstIntegrationTest}.
 */
@SpringBootTest
@EnableTestContainers({ContainerType.POSTGRES})
class SpringPropertiesFollowContainersSecondIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldPointSpringAtTheRunningContainer() {
    assertEquals(ContainerRegistry.getPostgres().getJdbcUrl(), environment.getProperty("spring.datasource.url"));
  }
}
