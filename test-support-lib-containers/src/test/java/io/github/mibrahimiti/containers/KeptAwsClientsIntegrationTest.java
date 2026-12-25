package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.URI;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.KeepContainers;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * With kept containers the application of an earlier test class keeps running, for example with a listener that asks its queue for messages. Its AWS clients
 * take the credentials and the region from the system properties of the library, so these have to be there for as long as the emulator is.
 */
@Timeout(120)
class KeptAwsClientsIntegrationTest {
  private static final String QUEUE = "orders";

  private URI endpoint;

  private static SqsClient clientFor(URI endpoint) {
    return SqsClient.builder().endpointOverride(endpoint).build();
  }

  private static List<String> queuesOf(SqsClient client) {
    return client.listQueues().queueUrls().stream().map(url -> url.substring(url.lastIndexOf('/') + 1)).toList();
  }

  @BeforeEach
  void startTheEmulatorWithAQueue() {
    DockerContainersManager.init(EnumSet.of(ContainerType.SQS));
    endpoint = ContainerRegistry.getSqs().getEndpoint();
    try (SqsClient client = clientFor(endpoint)) {
      client.createQueue(request -> request.queueName(QUEUE));
    }
  }

  @Test
  void shouldKeepOnlyWhatAClientNeedsAndNoAddress() {
    DockerContainersManager.endUse(KeepContainers.YES);

    assertEquals("test", System.getProperty("aws.accessKeyId"));
    assertNull(System.getProperty("spring.cloud.aws.sqs.endpoint"));

    RunningContainers.stopAll();
    assertNull(System.getProperty("aws.accessKeyId"));
  }

  @Test
  void shouldServeAClientThatIsBuiltAfterTheClassHasEnded() {
    DockerContainersManager.endUse(KeepContainers.YES);

    try (SqsClient client = clientFor(endpoint)) {
      assertEquals(List.of(QUEUE), queuesOf(client));
    }
  }

  @Test
  void shouldServeAClientThatWasBuiltBeforeTheClassEnded() {
    try (SqsClient client = clientFor(endpoint)) {
      assertEquals(List.of(QUEUE), queuesOf(client));

      DockerContainersManager.endUse(KeepContainers.YES);

      assertEquals(List.of(QUEUE), queuesOf(client));
    }
  }

  @Test
  void shouldServeAClientWhileTheNextClassUsesNoAwsService() {
    try (SqsClient client = clientFor(endpoint)) {
      assertEquals(List.of(QUEUE), queuesOf(client));

      DockerContainersManager.endUse(KeepContainers.YES);
      DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));

      assertEquals(List.of(QUEUE), queuesOf(client));
    }
  }

  @AfterEach
  void stopContainers() {
    RunningContainers.stopAll();
  }
}
