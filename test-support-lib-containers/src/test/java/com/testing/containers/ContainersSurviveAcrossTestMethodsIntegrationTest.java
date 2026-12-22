package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;

/**
 * Class-level containers must stay up for every test method of a Spring test class.
 * Whichever method runs second fails if containers are stopped after the first one.
 */
@SpringBootTest
@EnableTestContainers({ContainerType.POSTGRES})
class ContainersSurviveAcrossTestMethodsIntegrationTest {
  @Test
  void shouldKeepContainerRunningForOneTestMethod() {
    assertTrue(ContainerRegistry.getPostgres().isRunning());
  }

  @Test
  void shouldKeepContainerRunningForAnotherTestMethod() {
    assertTrue(ContainerRegistry.getPostgres().isRunning());
  }
}
