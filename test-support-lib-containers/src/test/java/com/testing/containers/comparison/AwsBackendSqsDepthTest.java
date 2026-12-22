package com.testing.containers.comparison;

import static com.testing.containers.comparison.AwsBackend.await;
import static com.testing.containers.comparison.AwsBackend.createQueue;
import static com.testing.containers.comparison.AwsBackend.pause;
import static com.testing.containers.comparison.AwsBackend.queueArn;
import static com.testing.containers.comparison.AwsBackend.queueAttribute;
import static com.testing.containers.comparison.AwsBackend.receive;
import static com.testing.containers.comparison.AwsBackend.uniqueName;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.BatchEntryIdsNotDistinctException;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.services.sqs.model.QueueDoesNotExistException;
import software.amazon.awssdk.services.sqs.model.QueueNameExistsException;
import software.amazon.awssdk.services.sqs.model.SendMessageBatchRequestEntry;
import software.amazon.awssdk.services.sqs.model.SqsException;

/**
 * SQS operations beyond the basics: delays, long polling, FIFO rules, receive counts, purge, redrive, tags and the errors for invalid requests.
 */
@EnabledIfSystemProperty(named = "aws.backend", matches = ".+")
class AwsBackendSqsDepthTest {
  private static SqsClient sqs;

  @BeforeAll
  static void connect() {
    sqs = AwsBackend.sqs();
  }

  private static String createFifoQueue(String prefix, boolean contentBasedDeduplication) {
    Map<QueueAttributeName, String> attributes = Map.of(
        QueueAttributeName.FIFO_QUEUE, "true",
        QueueAttributeName.CONTENT_BASED_DEDUPLICATION, String.valueOf(contentBasedDeduplication));
    return sqs.createQueue(request -> request.queueName(uniqueName(prefix) + ".fifo").attributes(attributes)).queueUrl();
  }

  private static List<Message> receiveWithSystemAttributes(String queueUrl) {
    return sqs.receiveMessage(request -> request.queueUrl(queueUrl).waitTimeSeconds(5).messageSystemAttributeNamesWithStrings("All")).messages();
  }

  @Test
  void sqsBlocksFifoGroupWhileMessageIsInFlight() {
    String queueUrl = createFifoQueue("in-flight", false);
    for (String body : List.of("first", "second")) {
      sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody(body).messageGroupId("group").messageDeduplicationId(body));
    }

    List<Message> firstRead = sqs.receiveMessage(request -> request.queueUrl(queueUrl).maxNumberOfMessages(1).waitTimeSeconds(5)).messages();
    assertEquals(1, firstRead.size());
    assertEquals("first", firstRead.get(0).body());
    assertTrue(receive(queueUrl, 1).isEmpty(), "The next message of the group was delivered while the first one was still in flight");

    sqs.deleteMessage(request -> request.queueUrl(queueUrl).receiptHandle(firstRead.get(0).receiptHandle()));
    List<Message> secondRead = receive(queueUrl, 5);
    assertEquals(1, secondRead.size());
    assertEquals("second", secondRead.get(0).body());
  }

  @Test
  void sqsDeduplicatesFifoMessagesByContent() {
    String queueUrl = createFifoQueue("content", true);
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("same").messageGroupId("group"));
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("same").messageGroupId("group"));

    List<Message> messages = receive(queueUrl, 5);
    assertEquals(1, messages.size());
    sqs.deleteMessage(request -> request.queueUrl(queueUrl).receiptHandle(messages.get(0).receiptHandle()));
    assertTrue(receive(queueUrl, 1).isEmpty(), "The message with the same content was delivered twice");
  }

  @Test
  void sqsDelaysMessages() {
    String queueUrl = createQueue("delayed", Map.of(QueueAttributeName.DELAY_SECONDS, "3"));
    long sentAt = System.nanoTime();
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("payload"));

    assertTrue(receive(queueUrl, 0).isEmpty(), "The message was delivered before its delay had passed");
    List<Message> messages = receive(queueUrl, 10);
    long waitedMillis = Duration.ofNanos(System.nanoTime() - sentAt).toMillis();

    assertEquals(1, messages.size());
    assertTrue(waitedMillis >= 2500, "The delayed message arrived after " + waitedMillis + " ms");
  }

  @Test
  void sqsLongPollingReturnsWhenMessageArrives() throws Exception {
    String queueUrl = createQueue("long-poll");
    long startedAt = System.nanoTime();
    CompletableFuture<List<Message>> waitingReceive = CompletableFuture.supplyAsync(() -> receive(queueUrl, 15));
    pause(Duration.ofSeconds(1));
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("payload"));

    List<Message> messages = waitingReceive.get(20, TimeUnit.SECONDS);
    long waitedMillis = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();

    assertEquals(1, messages.size());
    assertTrue(waitedMillis < 10000, "The waiting receive returned after " + waitedMillis + " ms");
  }

  @Test
  void sqsLongPollingWaitsOnEmptyQueue() {
    String queueUrl = createQueue("empty");
    long startedAt = System.nanoTime();

    List<Message> messages = receive(queueUrl, 2);
    long waitedMillis = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();

    assertTrue(messages.isEmpty());
    assertTrue(waitedMillis >= 1500, "The receive on an empty queue returned after " + waitedMillis + " ms");
  }

  @Test
  void sqsPurgesQueue() {
    String queueUrl = createQueue("purged");
    for (int i = 1; i <= 3; i++) {
      sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("payload"));
    }

    sqs.purgeQueue(request -> request.queueUrl(queueUrl));

    assertEquals("0", await(() -> queueAttribute(queueUrl, QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES), "0"));
    assertTrue(receive(queueUrl, 1).isEmpty());
  }

  @Test
  void sqsRedrivesDeadLetters() {
    String deadLetterQueueUrl = createQueue("dead-letters");
    String deadLetterQueueArn = queueArn(deadLetterQueueUrl);
    String redrivePolicy = "{\"deadLetterTargetArn\":\"" + deadLetterQueueArn + "\",\"maxReceiveCount\":\"1\"}";
    String queueUrl = createQueue("source", Map.of(QueueAttributeName.VISIBILITY_TIMEOUT, "1", QueueAttributeName.REDRIVE_POLICY, redrivePolicy));
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("poison"));
    assertEquals(1, receive(queueUrl, 5).size());
    pause(Duration.ofSeconds(2));
    assertTrue(receive(queueUrl, 2).isEmpty());
    assertEquals("1", await(() -> queueAttribute(deadLetterQueueUrl, QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES), "1"));

    sqs.startMessageMoveTask(request -> request.sourceArn(deadLetterQueueArn));

    List<Message> redriven = receive(queueUrl, 10);
    assertEquals(1, redriven.size());
    assertEquals("poison", redriven.get(0).body());
  }

  @Test
  void sqsRejectsDuplicateBatchIds() {
    String queueUrl = createQueue("batch");
    List<SendMessageBatchRequestEntry> entries = new ArrayList<>();
    entries.add(SendMessageBatchRequestEntry.builder().id("same").messageBody("first").build());
    entries.add(SendMessageBatchRequestEntry.builder().id("same").messageBody("second").build());

    assertThrows(BatchEntryIdsNotDistinctException.class, () -> sqs.sendMessageBatch(request -> request.queueUrl(queueUrl).entries(entries)));
  }

  @Test
  void sqsRejectsFifoMessageWithoutGroup() {
    String queueUrl = createFifoQueue("no-group", true);

    assertThrows(SqsException.class, () -> sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("payload")));
  }

  @Test
  void sqsRejectsQueueWithDifferentAttributes() {
    String queueName = uniqueName("existing");
    sqs.createQueue(request -> request.queueName(queueName).attributes(Map.of(QueueAttributeName.VISIBILITY_TIMEOUT, "10")));

    assertThrows(QueueNameExistsException.class,
        () -> sqs.createQueue(request -> request.queueName(queueName).attributes(Map.of(QueueAttributeName.VISIBILITY_TIMEOUT, "20"))));
  }

  @Test
  void sqsRejectsUnknownQueue() {
    String missingQueue = uniqueName("missing");

    assertThrows(QueueDoesNotExistException.class, () -> sqs.getQueueUrl(request -> request.queueName(missingQueue)));
  }

  @Test
  void sqsReportsReceiveCount() {
    String queueUrl = createQueue("counted");
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("payload"));

    List<Message> firstRead = receiveWithSystemAttributes(queueUrl);
    assertEquals(1, firstRead.size());
    assertEquals("1", firstRead.get(0).attributesAsStrings().get("ApproximateReceiveCount"));
    assertNotNull(firstRead.get(0).attributesAsStrings().get("SentTimestamp"));

    sqs.changeMessageVisibility(request -> request.queueUrl(queueUrl).receiptHandle(firstRead.get(0).receiptHandle()).visibilityTimeout(0));
    List<Message> secondRead = receiveWithSystemAttributes(queueUrl);
    assertEquals(1, secondRead.size());
    assertEquals("2", secondRead.get(0).attributesAsStrings().get("ApproximateReceiveCount"));
  }

  @Test
  void sqsTagsAndListsQueues() {
    String prefix = uniqueName("tagged");
    String queueUrl = sqs.createQueue(request -> request.queueName(prefix + "-queue")).queueUrl();

    sqs.tagQueue(request -> request.queueUrl(queueUrl).tags(Map.of("team", "quality")));

    assertEquals("quality", sqs.listQueueTags(request -> request.queueUrl(queueUrl)).tags().get("team"));
    assertTrue(sqs.listQueues(request -> request.queueNamePrefix(prefix)).queueUrls().contains(queueUrl));
  }
}
