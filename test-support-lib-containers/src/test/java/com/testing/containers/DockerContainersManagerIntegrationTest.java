package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.localstack.LocalStackContainer;

import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.services.DockerContainersManager;

/**
 * Starting containers must be repeatable: asking again for a container that is already running keeps that container.
 */
class DockerContainersManagerIntegrationTest {
  @AfterEach
  void stopContainers() {
    ContainerRegistry.cleanup();
  }

  @Test
  void shouldKeepRunningContainerWhenStartedAgain() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    GenericContainer<?> firstContainer = ContainerRegistry.get(ContainerType.WIREMOCK);

    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));

    assertSame(firstContainer, ContainerRegistry.get(ContainerType.WIREMOCK));
    assertTrue(firstContainer.isRunning());
  }

  @Test
  void shouldKeepRunningLocalStackWhenAnotherServiceIsAdded() {
    DockerContainersManager.init(EnumSet.of(ContainerType.SQS));
    LocalStackContainer sqsContainer = ContainerRegistry.getSqs();

    DockerContainersManager.init(EnumSet.of(ContainerType.SQS, ContainerType.DYNAMODB));

    assertSame(sqsContainer, ContainerRegistry.getSqs());
    assertTrue(sqsContainer.isRunning());
    assertTrue(ContainerRegistry.getDynamoDb().isRunning());
  }

  @Test
  void shouldStartNothingForNoContainerTypes() {
    DockerContainersManager.init(EnumSet.noneOf(ContainerType.class));

    for (ContainerType containerType : ContainerType.values()) {
      assertFalse(ContainerRegistry.isEnabled(containerType));
    }
  }
}
