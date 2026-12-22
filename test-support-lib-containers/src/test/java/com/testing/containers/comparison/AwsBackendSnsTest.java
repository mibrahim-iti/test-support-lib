package com.testing.containers.comparison;

import static com.testing.containers.comparison.AwsBackend.createQueue;
import static com.testing.containers.comparison.AwsBackend.queueArn;
import static com.testing.containers.comparison.AwsBackend.receive;
import static com.testing.containers.comparison.AwsBackend.uniqueName;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;
import software.amazon.awssdk.services.sns.model.NotFoundException;
import software.amazon.awssdk.services.sns.model.PublishBatchRequestEntry;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

/**
 * SNS as services use it: a topic that delivers into SQS queues, wrapped or raw, filtered by message attributes, one by one or as a batch.
 */
@EnabledIfSystemProperty(named = "aws.backend", matches = ".+")
class AwsBackendSnsTest {
  private static final String RAW_DELIVERY = "RawMessageDelivery";
  private static SnsClient sns;

  @BeforeAll
  static void connect() {
    sns = AwsBackend.sns();
  }

  private static String createTopic() {
    return sns.createTopic(request -> request.name(uniqueName("topic"))).topicArn();
  }

  private static List<String> receiveBodies(String queueUrl, int expected) {
    List<String> bodies = new ArrayList<>();
    for (int attempt = 0; attempt < 5 && bodies.size() < expected; attempt++) {
      for (Message message : receive(queueUrl, 3)) {
        bodies.add(message.body());
      }
    }
    return bodies.stream().sorted().toList();
  }

  /**
   * Subscribes the queue and, as on AWS, first allows the topic to send to it. Without that policy AWS drops the messages silently.
   */
  private static String subscribe(String topicArn, String queueUrl, Map<String, String> attributes) {
    String queueArn = queueArn(queueUrl);
    String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\",\"Principal\":{\"Service\":\"sns.amazonaws.com\"},"
        + "\"Action\":\"sqs:SendMessage\",\"Resource\":\"" + queueArn + "\",\"Condition\":{\"ArnEquals\":{\"aws:SourceArn\":\"" + topicArn + "\"}}}]}";
    AwsBackend.sqs().setQueueAttributes(request -> request.queueUrl(queueUrl).attributes(Map.of(QueueAttributeName.POLICY, policy)));
    return sns.subscribe(request -> request
        .topicArn(topicArn)
        .protocol("sqs")
        .endpoint(queueArn)
        .attributes(attributes)
        .returnSubscriptionArn(true)).subscriptionArn();
  }

  @Test
  void snsCreatesTopicAndListsIt() {
    String topicArn = createTopic();

    assertTrue(topicArn.startsWith("arn:aws:sns:us-east-1:"), "Unexpected topic ARN " + topicArn);
    assertTrue(sns.listTopicsPaginator().topics().stream().anyMatch(topic -> topicArn.equals(topic.topicArn())), "The topic is not listed");
    assertEquals(topicArn, sns.getTopicAttributes(request -> request.topicArn(topicArn)).attributes().get("TopicArn"));
  }

  @Test
  void snsDeliversBatchToQueue() {
    String topicArn = createTopic();
    String queueUrl = createQueue("sns-batch");
    subscribe(topicArn, queueUrl, Map.of(RAW_DELIVERY, "true"));

    int accepted = sns.publishBatch(request -> request.topicArn(topicArn).publishBatchRequestEntries(
        PublishBatchRequestEntry.builder().id("1").message("first").build(),
        PublishBatchRequestEntry.builder().id("2").message("second").build())).successful().size();

    assertEquals(2, accepted);
    assertEquals(List.of("first", "second"), receiveBodies(queueUrl, 2));
  }

  @Test
  void snsDeliversOnlyMessagesThatMatchTheFilter() {
    String topicArn = createTopic();
    String queueUrl = createQueue("sns-filter");
    subscribe(topicArn, queueUrl, Map.of(RAW_DELIVERY, "true", "FilterPolicy", "{\"kind\":[\"order\"]}"));

    for (String kind : List.of("invoice", "order")) {
      MessageAttributeValue attribute = MessageAttributeValue.builder().dataType("String").stringValue(kind).build();
      sns.publish(request -> request.topicArn(topicArn).message("a new " + kind).messageAttributes(Map.of("kind", attribute)));
    }

    assertEquals(List.of("a new order"), receiveBodies(queueUrl, 2));
  }

  @Test
  void snsDeliversRawMessageToQueue() {
    String topicArn = createTopic();
    String queueUrl = createQueue("sns-raw");
    subscribe(topicArn, queueUrl, Map.of(RAW_DELIVERY, "true"));

    sns.publish(request -> request.topicArn(topicArn).message("exactly this"));

    assertEquals(List.of("exactly this"), receiveBodies(queueUrl, 1));
  }

  @Test
  void snsDeliversToEverySubscribedQueue() {
    String topicArn = createTopic();
    String firstQueue = createQueue("sns-fan-out");
    String secondQueue = createQueue("sns-fan-out");
    subscribe(topicArn, firstQueue, Map.of(RAW_DELIVERY, "true"));
    subscribe(topicArn, secondQueue, Map.of(RAW_DELIVERY, "true"));

    sns.publish(request -> request.topicArn(topicArn).message("for everyone"));

    assertEquals(List.of("for everyone"), receiveBodies(firstQueue, 1));
    assertEquals(List.of("for everyone"), receiveBodies(secondQueue, 1));
  }

  @Test
  void snsDeliversWrappedMessageToQueue() {
    String topicArn = createTopic();
    String queueUrl = createQueue("sns-wrapped");
    subscribe(topicArn, queueUrl, Map.of());

    sns.publish(request -> request.topicArn(topicArn).subject("greeting").message("wrapped text"));

    List<String> bodies = receiveBodies(queueUrl, 1);
    assertEquals(1, bodies.size());
    String body = bodies.get(0).replace(" ", "");
    assertTrue(body.contains("\"Type\":\"Notification\""), "The envelope has no type: " + body);
    assertTrue(body.contains("\"Message\":\"wrappedtext\""), "The envelope has no message: " + body);
    assertTrue(body.contains("\"Subject\":\"greeting\""), "The envelope has no subject: " + body);
    assertTrue(body.contains("\"TopicArn\":\"" + topicArn + "\""), "The envelope has no topic: " + body);
  }

  @Test
  void snsRejectsPublishToUnknownTopic() {
    String missingTopicArn = createTopic() + "-missing";

    assertThrows(NotFoundException.class, () -> sns.publish(request -> request.topicArn(missingTopicArn).message("lost")));
  }

  @Test
  void snsStopsDeliveryAfterUnsubscribe() {
    String topicArn = createTopic();
    String queueUrl = createQueue("sns-unsubscribed");
    String subscriptionArn = subscribe(topicArn, queueUrl, Map.of(RAW_DELIVERY, "true"));

    sns.unsubscribe(request -> request.subscriptionArn(subscriptionArn));
    sns.publish(request -> request.topicArn(topicArn).message("nobody listens"));

    assertTrue(receive(queueUrl, 2).isEmpty(), "A message arrived after the subscription was removed");
  }
}
