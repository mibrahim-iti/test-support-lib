package com.testing.containers.comparison;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.SdkHttpConfigurationOption;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.PutRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;
import software.amazon.awssdk.services.dynamodb.model.ReturnValue;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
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
import software.amazon.awssdk.utils.AttributeMap;

/**
 * Runs the same DynamoDB and SQS operations against one AWS emulator, so several emulators can be compared. It only runs when the system property
 * {@code aws.backend} names the emulator. The emulator is either started from the image in {@code aws.backend.image}, or it already runs at the address in
 * {@code aws.backend.endpoint}.
 */
@EnabledIfSystemProperty(named = "aws.backend", matches = ".+")
class AwsBackendComparisonTest {
  private static final int GATEWAY_PORT = 4566;
  private static final String GSI_NAME = "by-group";
  private static GenericContainer<?> container;
  private static DynamoDbClient dynamoDb;
  private static SqsClient sqs;

  @BeforeAll
  static void startBackend() throws IOException {
    String endpoint = System.getProperty("aws.backend.endpoint", "");
    AwsCredentialsProvider credentials;
    long startedAt = System.nanoTime();

    if (endpoint.isBlank()) {
      container = new GenericContainer<>(DockerImageName.parse(System.getProperty("aws.backend.image")))
          .withExposedPorts(GATEWAY_PORT)
          .waitingFor(Wait.forHttp("/_localstack/health").forPort(GATEWAY_PORT).forStatusCode(200).withStartupTimeout(Duration.ofMinutes(2)));
      container.start();
      endpoint = "http://" + container.getHost() + ":" + container.getMappedPort(GATEWAY_PORT);
      credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"));
    } else {
      // An emulator that runs outside this test announces its credentials through the usual AWS environment variables and files
      credentials = DefaultCredentialsProvider.builder().build();
    }
    long startupMillis = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
    Files.writeString(Path.of("target", "aws-backend-startup-millis.txt"), String.valueOf(startupMillis));

    // One of the emulators serves HTTPS with a certificate of its own, which is acceptable for a comparison on the local machine
    SdkHttpClient httpClient = ApacheHttpClient.builder()
        .buildWithDefaults(AttributeMap.builder().put(SdkHttpConfigurationOption.TRUST_ALL_CERTIFICATES, Boolean.TRUE).build());
    URI endpointUri = URI.create(endpoint);
    dynamoDb = DynamoDbClient.builder().endpointOverride(endpointUri).region(Region.US_EAST_1).credentialsProvider(credentials).httpClient(httpClient).build();
    sqs = SqsClient.builder().endpointOverride(endpointUri).region(Region.US_EAST_1).credentialsProvider(credentials).httpClient(httpClient).build();
  }

  @AfterAll
  static void stopBackend() {
    if (dynamoDb != null) {
      dynamoDb.close();
    }
    if (sqs != null) {
      sqs.close();
    }
    if (container != null) {
      container.stop();
    }
  }

  private static <T> T await(Supplier<T> supplier, T expected) {
    T actual = supplier.get();
    for (int attempt = 0; attempt < 20 && !expected.equals(actual); attempt++) {
      pause(Duration.ofMillis(500));
      actual = supplier.get();
    }
    return actual;
  }

  private static String createQueue(String prefix) {
    return sqs.createQueue(request -> request.queueName(uniqueName(prefix))).queueUrl();
  }

  private static String createTable() {
    String tableName = uniqueName("items");
    dynamoDb.createTable(request -> request
        .tableName(tableName)
        .billingMode(BillingMode.PAY_PER_REQUEST)
        .keySchema(
            KeySchemaElement.builder().attributeName("pk").keyType(KeyType.HASH).build(),
            KeySchemaElement.builder().attributeName("sk").keyType(KeyType.RANGE).build())
        .attributeDefinitions(
            AttributeDefinition.builder().attributeName("pk").attributeType(ScalarAttributeType.S).build(),
            AttributeDefinition.builder().attributeName("sk").attributeType(ScalarAttributeType.N).build(),
            AttributeDefinition.builder().attributeName("groupKey").attributeType(ScalarAttributeType.S).build())
        .globalSecondaryIndexes(GlobalSecondaryIndex.builder()
            .indexName(GSI_NAME)
            .keySchema(KeySchemaElement.builder().attributeName("groupKey").keyType(KeyType.HASH).build())
            .projection(projection -> projection.projectionType(ProjectionType.ALL))
            .build()));
    dynamoDb.waiter().waitUntilTableExists(request -> request.tableName(tableName));
    return tableName;
  }

  private static Map<String, AttributeValue> item(String pk, int sk, String groupKey) {
    return Map.of("pk", AttributeValue.fromS(pk), "sk", AttributeValue.fromN(String.valueOf(sk)), "groupKey", AttributeValue.fromS(groupKey));
  }

  private static boolean itemExists(String table, Map<String, AttributeValue> key) {
    return dynamoDb.getItem(request -> request.tableName(table).key(key).consistentRead(true)).hasItem();
  }

  private static Map<String, AttributeValue> key(String pk, int sk) {
    return Map.of("pk", AttributeValue.fromS(pk), "sk", AttributeValue.fromN(String.valueOf(sk)));
  }

  private static void pause(Duration duration) {
    try {
      Thread.sleep(duration.toMillis());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  private static String queueArn(String queueUrl) {
    return queueAttribute(queueUrl, QueueAttributeName.QUEUE_ARN);
  }

  private static String queueAttribute(String queueUrl, QueueAttributeName name) {
    return sqs.getQueueAttributes(request -> request.queueUrl(queueUrl).attributeNames(name)).attributes().get(name);
  }

  private static List<Message> receive(String queueUrl, int waitSeconds) {
    return sqs.receiveMessage(request -> request
        .queueUrl(queueUrl)
        .maxNumberOfMessages(10)
        .waitTimeSeconds(waitSeconds)
        .messageAttributeNames("All")).messages();
  }

  private static String uniqueName(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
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
