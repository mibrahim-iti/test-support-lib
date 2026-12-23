package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.exceptions.ContainerNotEnabledException;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

@EnableTestContainers({ContainerType.ARTEMIS, ContainerType.DYNAMODB, ContainerType.POSTGRES, ContainerType.SQS})
class ContainersIntegrationJunitClassLevelTest {
  @Test
  void shouldNotStartAContainerThatWasNotAskedFor() {
    ContainerNotEnabledException notEnabled = assertThrowsExactly(ContainerNotEnabledException.class, ContainerRegistry::getWireMock);

    assertEquals("wiremock container is not enabled", notEnabled.getMessage());
  }

  @Test
  void shouldStartArtemisContainer() {
    assertTrue(ContainerRegistry.getArtemis().isRunning());
  }

  @Test
  void shouldStartDynamoDbContainer() {
    assertTrue(ContainerRegistry.getDynamoDb().isRunning());
  }

  @Test
  void shouldStartPostgresContainer() {
    assertTrue(ContainerRegistry.getPostgres().isRunning());
  }

  @Test
  void shouldStartSqsContainer() {
    assertTrue(ContainerRegistry.getSqs().isRunning());
  }
}
