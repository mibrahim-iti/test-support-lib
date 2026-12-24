package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;

import com.github.tomakehurst.wiremock.client.WireMock;

import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.registry.WireMockStubRegistry;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.WireMockStubManager;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Starting containers must be repeatable: asking again for a container that is already running keeps that container.
 */
class DockerContainersManagerIntegrationTest {
  @Test
  void shouldKeepRunningContainerWhenStartedAgain() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    GenericContainer<?> firstContainer = ContainerRegistry.get(ContainerType.WIREMOCK);

    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));

    assertSame(firstContainer, ContainerRegistry.get(ContainerType.WIREMOCK));
    assertTrue(firstContainer.isRunning());
  }

  @Test
  void shouldServeAnotherAwsServiceFromTheRunningEmulator() {
    DockerContainersManager.init(EnumSet.of(ContainerType.SQS));
    AwsEmulatorContainer sqsContainer = ContainerRegistry.getSqs();

    DockerContainersManager.init(EnumSet.of(ContainerType.SQS, ContainerType.DYNAMODB));

    assertSame(sqsContainer, ContainerRegistry.getSqs());
    assertSame(sqsContainer, ContainerRegistry.getDynamoDb());
    assertTrue(sqsContainer.isRunning());
  }

  @Test
  void shouldServeSqsFromTheEmulatorThatRunsForDynamoDb() {
    DockerContainersManager.init(EnumSet.of(ContainerType.DYNAMODB));
    AwsEmulatorContainer dynamoDbContainer = ContainerRegistry.getDynamoDb();

    DockerContainersManager.init(EnumSet.of(ContainerType.SQS));

    assertSame(dynamoDbContainer, ContainerRegistry.getSqs());
    assertEquals("us-east-1", dynamoDbContainer.getRegion());
    assertEquals("test", dynamoDbContainer.getAccessKey());
    assertEquals("test", dynamoDbContainer.getSecretKey());
    String expectedEndpoint = "http://" + dynamoDbContainer.getHost() + ":" + dynamoDbContainer.getMappedPort(AwsEmulatorContainer.PORT);
    assertEquals(expectedEndpoint, dynamoDbContainer.getEndpoint().toString());
  }

  @Test
  void shouldAddNoStubWhenOneOfThemIsNotValid() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> WireMockStubManager.apply(PathWithoutSlash.class));

    assertTrue(failure.getMessage().contains("\"api\""), failure.getMessage());
    assertTrue(WireMockStubRegistry.getWireMockStubs().isEmpty());
    assertTrue(WireMock.listAllStubMappings().getMappings().isEmpty());
  }

  @Test
  void shouldRemoveThePropertiesWhenTheContainersStop() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK, ContainerType.SQS));
    String baseUrl = ContainerRegistry.getWireMock().getBaseUrl();
    assertEquals(baseUrl, System.getProperty("wiremock.server.base-url"));
    assertEquals(String.valueOf(ContainerRegistry.getWireMock().getPort()), System.getProperty("wiremock.server.port"));
    assertEquals(ContainerRegistry.getSqs().getEndpoint().toString(), System.getProperty("spring.cloud.aws.sqs.endpoint"));

    RunningContainers.stopAll();

    assertNull(System.getProperty("wiremock.server.base-url"));
    assertNull(System.getProperty("wiremock.server.port"));
    assertNull(System.getProperty("spring.cloud.aws.sqs.endpoint"));
    assertNull(System.getProperty("aws.secretAccessKey"));
  }

  @Test
  void shouldStartNothingForNoContainerTypes() {
    DockerContainersManager.init(EnumSet.noneOf(ContainerType.class));

    for (ContainerType containerType : ContainerType.values()) {
      assertFalse(ContainerRegistry.isEnabled(containerType));
    }
  }

  @AfterEach
  void stopContainers() {
    RunningContainers.stopAll();
  }

  @WireMockStub(path = "/api/greeting")
  @WireMockStub(path = "api")
  static class PathWithoutSlash {
  }
}
