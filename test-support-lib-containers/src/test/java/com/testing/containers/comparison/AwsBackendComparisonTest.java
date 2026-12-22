package com.testing.containers.comparison;

import static com.testing.containers.comparison.AwsBackend.GSI_NAME;
import static com.testing.containers.comparison.AwsBackend.await;
import static com.testing.containers.comparison.AwsBackend.createQueue;
import static com.testing.containers.comparison.AwsBackend.createTable;
import static com.testing.containers.comparison.AwsBackend.item;
import static com.testing.containers.comparison.AwsBackend.itemExists;
import static com.testing.containers.comparison.AwsBackend.key;
import static com.testing.containers.comparison.AwsBackend.pause;
import static com.testing.containers.comparison.AwsBackend.queueArn;
import static com.testing.containers.comparison.AwsBackend.queueAttribute;
import static com.testing.containers.comparison.AwsBackend.receive;
import static com.testing.containers.comparison.AwsBackend.uniqueName;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.PutRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;
import software.amazon.awssdk.services.dynamodb.model.ReturnValue;
import software.amazon.awssdk.services.dynamodb.model.Select;
import software.amazon.awssdk.services.dynamodb.model.TableDescription;
import software.amazon.awssdk.services.dynamodb.model.TableStatus;
import software.amazon.awssdk.services.dynamodb.model.TimeToLiveStatus;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.dynamodb.model.WriteRequest;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.services.sqs.model.SendMessageBatchRequestEntry;
import software.amazon.awssdk.services.sqs.model.SendMessageBatchResponse;

/**
 * The basic DynamoDB and SQS operations. It only runs when the system property {@code aws.backend} names the emulator, see {@link AwsBackend}.
 */
@EnabledIfSystemProperty(named = "aws.backend", matches = ".+")
class AwsBackendComparisonTest {
  private static DynamoDbClient dynamoDb;
  private static SqsClient sqs;

  @BeforeAll
  static void connect() {
    dynamoDb = AwsBackend.dynamoDb();
    sqs = AwsBackend.sqs();
  }

  @Test
  void dynamoDbBatchWritesAndScans() {
    String table = createTable();
    List<WriteRequest> writes = new ArrayList<>();
    for (int i = 1; i <= 25; i++) {
      writes.add(WriteRequest.builder().putRequest(PutRequest.builder().item(item("batch", i, "g")).build()).build());
    }

    assertTrue(dynamoDb.batchWriteItem(request -> request.requestItems(Map.of(table, writes))).unprocessedItems().isEmpty());

    assertEquals(25, dynamoDb.scan(request -> request.tableName(table).select(Select.COUNT).consistentRead(true)).count());
  }

  @Test
  void dynamoDbCreatesAndDescribesTable() {
    String table = createTable();

    TableDescription description = dynamoDb.describeTable(request -> request.tableName(table)).table();

    assertEquals(TableStatus.ACTIVE, description.tableStatus());
    assertEquals(2, description.keySchema().size());
    assertEquals(1, description.globalSecondaryIndexes().size());
  }

  @Test
  void dynamoDbEnablesTimeToLive() {
    String table = createTable();

    dynamoDb.updateTimeToLive(request -> request.tableName(table).timeToLiveSpecification(ttl -> ttl.enabled(true).attributeName("expiresAt")));

    TimeToLiveStatus status = dynamoDb.describeTimeToLive(request -> request.tableName(table)).timeToLiveDescription().timeToLiveStatus();
    assertTrue(status == TimeToLiveStatus.ENABLED || status == TimeToLiveStatus.ENABLING, "Time to live status is " + status);
  }

  @Test
  void dynamoDbPutsAndGetsItem() {
    String table = createTable();
    dynamoDb.putItem(request -> request.tableName(table).item(item("order", 1, "g")));

    Map<String, AttributeValue> found = dynamoDb.getItem(request -> request.tableName(table).key(key("order", 1)).consistentRead(true)).item();

    assertEquals("g", found.get("groupKey").s());
    assertEquals("1", found.get("sk").n());
  }

  @Test
  void dynamoDbQueriesByKeyCondition() {
    String table = createTable();
    for (int i = 1; i <= 5; i++) {
      int sortKey = i;
      dynamoDb.putItem(request -> request.tableName(table).item(item("order", sortKey, "g")));
    }
    Map<String, AttributeValue> values = Map.of(":pk", AttributeValue.fromS("order"), ":low", AttributeValue.fromN("2"), ":high", AttributeValue.fromN("4"));

    QueryResponse descending = dynamoDb.query(request -> request
        .tableName(table)
        .keyConditionExpression("pk = :pk AND sk BETWEEN :low AND :high")
        .expressionAttributeValues(values)
        .scanIndexForward(false)
        .consistentRead(true));

    assertEquals(3, descending.count());
    assertEquals("4", descending.items().get(0).get("sk").n());
  }

  @Test
  void dynamoDbQueriesGlobalSecondaryIndex() {
    String table = createTable();
    dynamoDb.putItem(request -> request.tableName(table).item(item("a", 1, "blue")));
    dynamoDb.putItem(request -> request.tableName(table).item(item("b", 1, "blue")));
    dynamoDb.putItem(request -> request.tableName(table).item(item("c", 1, "red")));

    Integer blueItems = await(() -> dynamoDb.query(request -> request
        .tableName(table)
        .indexName(GSI_NAME)
        .keyConditionExpression("groupKey = :groupKey")
        .expressionAttributeValues(Map.of(":groupKey", AttributeValue.fromS("blue")))).count(), 2);

    assertEquals(2, blueItems);
  }

  @Test
  void dynamoDbRejectsFailedCondition() {
    String table = createTable();
    dynamoDb.putItem(request -> request.tableName(table).item(item("order", 1, "g")).conditionExpression("attribute_not_exists(pk)"));

    assertThrows(ConditionalCheckFailedException.class,
        () -> dynamoDb.putItem(request -> request.tableName(table).item(item("order", 1, "g")).conditionExpression("attribute_not_exists(pk)")));
  }

  @Test
  void dynamoDbRunsTransactions() {
    String table = createTable();
    dynamoDb.putItem(request -> request.tableName(table).item(item("existing", 1, "g")));
    TransactWriteItem newItem = TransactWriteItem.builder().put(Put.builder().tableName(table).item(item("new", 1, "g")).build()).build();
    TransactWriteItem secondNewItem = TransactWriteItem.builder().put(Put.builder().tableName(table).item(item("new", 2, "g")).build()).build();
    TransactWriteItem conflictingItem = TransactWriteItem.builder()
        .put(Put.builder().tableName(table).item(item("existing", 1, "g")).conditionExpression("attribute_not_exists(pk)").build())
        .build();

    assertThrows(TransactionCanceledException.class, () -> dynamoDb.transactWriteItems(request -> request.transactItems(newItem, conflictingItem)));
    assertFalse(itemExists(table, key("new", 1)), "A cancelled transaction wrote an item");

    dynamoDb.transactWriteItems(request -> request.transactItems(newItem, secondNewItem));
    assertTrue(itemExists(table, key("new", 1)));
    assertTrue(itemExists(table, key("new", 2)));
  }

  @Test
  void dynamoDbUpdatesWithExpression() {
    String table = createTable();
    Map<String, String> names = Map.of("#label", "labelText", "#hits", "hitCount");
    Map<String, AttributeValue> values = Map.of(":label", AttributeValue.fromS("first"), ":one", AttributeValue.fromN("1"));

    for (int expectedHits = 1; expectedHits <= 2; expectedHits++) {
      Map<String, AttributeValue> updated = dynamoDb.updateItem(request -> request
          .tableName(table)
          .key(key("counter", 1))
          .updateExpression("SET #label = :label ADD #hits :one")
          .expressionAttributeNames(names)
          .expressionAttributeValues(values)
          .returnValues(ReturnValue.ALL_NEW)).attributes();

      assertEquals(String.valueOf(expectedHits), updated.get("hitCount").n());
      assertEquals("first", updated.get("labelText").s());
    }
  }

  @Test
  void sqsCreatesQueueAndFindsItByName() {
    String queueName = uniqueName("named");
    String createdUrl = sqs.createQueue(request -> request.queueName(queueName)).queueUrl();

    assertNotNull(createdUrl);
    assertEquals(createdUrl, sqs.getQueueUrl(request -> request.queueName(queueName)).queueUrl());
  }

  @Test
  void sqsFifoKeepsOrderAndDeduplicates() {
    String queueUrl = sqs.createQueue(request -> request.queueName(uniqueName("ordered") + ".fifo").attributes(Map.of(QueueAttributeName.FIFO_QUEUE, "true")))
        .queueUrl();
    for (String body : List.of("first", "second", "third", "first")) {
      sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody(body).messageGroupId("group").messageDeduplicationId(body));
    }

    List<String> bodies = new ArrayList<>();
    for (int attempt = 0; attempt < 5 && bodies.size() < 3; attempt++) {
      for (Message message : receive(queueUrl, 2)) {
        bodies.add(message.body());
        sqs.deleteMessage(request -> request.queueUrl(queueUrl).receiptHandle(message.receiptHandle()));
      }
    }

    assertEquals(List.of("first", "second", "third"), bodies);
    assertTrue(receive(queueUrl, 1).isEmpty(), "The duplicate message was delivered");
  }

  @Test
  void sqsHidesMessageDuringVisibilityTimeout() {
    String queueUrl = sqs.createQueue(request -> request.queueName(uniqueName("hidden")).attributes(Map.of(QueueAttributeName.VISIBILITY_TIMEOUT, "30")))
        .queueUrl();
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("payload"));

    List<Message> firstRead = receive(queueUrl, 5);
    assertEquals(1, firstRead.size());
    assertTrue(receive(queueUrl, 1).isEmpty(), "The message was visible during its visibility timeout");

    sqs.changeMessageVisibility(request -> request.queueUrl(queueUrl).receiptHandle(firstRead.get(0).receiptHandle()).visibilityTimeout(0));
    assertEquals(1, receive(queueUrl, 5).size());
  }

  @Test
  void sqsKeepsMessageAttributes() {
    String queueUrl = createQueue("attributes");
    Map<String, MessageAttributeValue> attributes = Map.of(
        "kind", MessageAttributeValue.builder().dataType("String").stringValue("order").build(),
        "amount", MessageAttributeValue.builder().dataType("Number").stringValue("42").build());
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("payload").messageAttributes(attributes));

    List<Message> messages = receive(queueUrl, 5);

    assertEquals(1, messages.size());
    assertEquals("order", messages.get(0).messageAttributes().get("kind").stringValue());
    assertEquals("42", messages.get(0).messageAttributes().get("amount").stringValue());
    assertEquals("Number", messages.get(0).messageAttributes().get("amount").dataType());
  }

  @Test
  void sqsMovesMessageToDeadLetterQueue() {
    String deadLetterQueueUrl = createQueue("dead-letters");
    String redrivePolicy = "{\"deadLetterTargetArn\":\"" + queueArn(deadLetterQueueUrl) + "\",\"maxReceiveCount\":\"1\"}";
    String queueUrl = sqs.createQueue(request -> request
        .queueName(uniqueName("source"))
        .attributes(Map.of(QueueAttributeName.VISIBILITY_TIMEOUT, "1", QueueAttributeName.REDRIVE_POLICY, redrivePolicy))).queueUrl();
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("poison"));

    assertEquals(1, receive(queueUrl, 5).size());
    pause(Duration.ofSeconds(2));
    assertTrue(receive(queueUrl, 2).isEmpty(), "The message came back although it had reached its maximum receive count");

    List<Message> deadLetters = receive(deadLetterQueueUrl, 5);
    assertEquals(1, deadLetters.size());
    assertEquals("poison", deadLetters.get(0).body());
  }

  @Test
  void sqsSendsBatch() {
    String queueUrl = createQueue("batch");
    List<SendMessageBatchRequestEntry> entries = new ArrayList<>();
    for (int i = 1; i <= 10; i++) {
      entries.add(SendMessageBatchRequestEntry.builder().id("message-" + i).messageBody("payload-" + i).build());
    }

    SendMessageBatchResponse response = sqs.sendMessageBatch(request -> request.queueUrl(queueUrl).entries(entries));

    assertEquals(10, response.successful().size());
    assertTrue(response.failed().isEmpty());
    assertEquals("10", await(() -> queueAttribute(queueUrl, QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES), "10"));
  }

  @Test
  void sqsSendsReceivesAndDeletes() {
    String queueUrl = sqs.createQueue(request -> request.queueName(uniqueName("plain")).attributes(Map.of(QueueAttributeName.VISIBILITY_TIMEOUT, "1")))
        .queueUrl();
    sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("payload"));

    List<Message> messages = receive(queueUrl, 5);
    assertEquals(1, messages.size());
    assertEquals("payload", messages.get(0).body());

    sqs.deleteMessage(request -> request.queueUrl(queueUrl).receiptHandle(messages.get(0).receiptHandle()));
    pause(Duration.ofSeconds(2));
    assertTrue(receive(queueUrl, 1).isEmpty(), "A deleted message was delivered again");
  }
}
