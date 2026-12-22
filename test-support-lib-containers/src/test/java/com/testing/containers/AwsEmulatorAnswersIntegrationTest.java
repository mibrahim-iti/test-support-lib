package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;

/**
 * AWS clients reach the emulator the way an application does: they take the credentials and the region from the system properties the library sets, and only
 * the endpoint from the container.
 */
@EnableTestContainers({ContainerType.S3, ContainerType.SQS})
class AwsEmulatorAnswersIntegrationTest {
  @Test
  void shouldDeliverAMessage() {
    try (SqsClient sqs = SqsClient.builder().endpointOverride(ContainerRegistry.getSqs().getEndpoint()).build()) {
      String queueUrl = sqs.createQueue(request -> request.queueName("orders")).queueUrl();
      sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("order 1"));

      List<Message> messages = sqs.receiveMessage(request -> request.queueUrl(queueUrl).waitTimeSeconds(5)).messages();

      assertEquals(1, messages.size());
      assertEquals("order 1", messages.get(0).body());
    }
  }

  @Test
  void shouldStoreAndReturnAnObject() {
    try (S3Client s3 = S3Client.builder().endpointOverride(ContainerRegistry.getS3().getEndpoint()).forcePathStyle(true).build()) {
      s3.createBucket(request -> request.bucket("documents"));
      s3.putObject(request -> request.bucket("documents").key("greeting.txt"), RequestBody.fromString("hello"));

      assertEquals("hello", s3.getObjectAsBytes(request -> request.bucket("documents").key("greeting.txt")).asUtf8String());
    }
  }
}
