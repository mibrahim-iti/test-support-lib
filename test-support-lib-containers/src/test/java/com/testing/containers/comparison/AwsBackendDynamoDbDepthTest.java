package com.testing.containers.comparison;

import static com.testing.containers.comparison.AwsBackend.await;
import static com.testing.containers.comparison.AwsBackend.createTable;
import static com.testing.containers.comparison.AwsBackend.item;
import static com.testing.containers.comparison.AwsBackend.key;
import static com.testing.containers.comparison.AwsBackend.uniqueName;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BatchGetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.CancellationReason;
import software.amazon.awssdk.services.dynamodb.model.ConditionCheck;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.ExecuteStatementResponse;
import software.amazon.awssdk.services.dynamodb.model.Get;
import software.amazon.awssdk.services.dynamodb.model.ItemResponse;
import software.amazon.awssdk.services.dynamodb.model.KeysAndAttributes;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.PutRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;
import software.amazon.awssdk.services.dynamodb.model.Record;
import software.amazon.awssdk.services.dynamodb.model.ResourceInUseException;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.dynamodb.model.Shard;
import software.amazon.awssdk.services.dynamodb.model.ShardIteratorType;
import software.amazon.awssdk.services.dynamodb.model.TransactGetItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.dynamodb.model.WriteRequest;
import software.amazon.awssdk.services.dynamodb.streams.DynamoDbStreamsClient;

/**
 * DynamoDB operations beyond the basics: streams, PartiQL, pagination, filters, transactions with reasons and the errors for invalid requests.
 */
@EnabledIfSystemProperty(named = "aws.backend", matches = ".+")
class AwsBackendDynamoDbDepthTest {
  private static DynamoDbClient dynamoDb;
  private static DynamoDbStreamsClient streams;

  @BeforeAll
  static void connect() {
    dynamoDb = AwsBackend.dynamoDb();
    streams = AwsBackend.dynamoDbStreams();
  }

  private static Map<String, AttributeValue> itemWithAmount(String pk, int sk, int amount) {
    Map<String, AttributeValue> item = new HashMap<>(item(pk, sk, "g"));
    item.put("amount", AttributeValue.fromN(String.valueOf(amount)));
    return item;
  }

  private static List<String> streamEvents(String streamArn) {
    List<String> events = new ArrayList<>();
    for (Shard shard : streams.describeStream(request -> request.streamArn(streamArn)).streamDescription().shards()) {
      String iterator = streams.getShardIterator(request -> request
          .streamArn(streamArn)
          .shardId(shard.shardId())
          .shardIteratorType(ShardIteratorType.TRIM_HORIZON)).shardIterator();
      for (Record changeRecord : streams.getRecords(request -> request.shardIterator(iterator)).records()) {
        events.add(changeRecord.eventNameAsString());
      }
    }
    return events;
  }

  private static void writeItems(String table, int count) {
    List<WriteRequest> writes = new ArrayList<>();
    for (int i = 1; i <= count; i++) {
      writes.add(WriteRequest.builder().putRequest(PutRequest.builder().item(itemWithAmount("order", i, i * 10)).build()).build());
    }
    dynamoDb.batchWriteItem(request -> request.requestItems(Map.of(table, writes)));
  }

  @Test
  void dynamoDbBatchGetsItems() {
    String table = createTable();
    writeItems(table, 3);
    KeysAndAttributes keys = KeysAndAttributes.builder().keys(List.of(key("order", 1), key("order", 3), key("missing", 1))).consistentRead(true).build();

    BatchGetItemResponse response = dynamoDb.batchGetItem(request -> request.requestItems(Map.of(table, keys)));

    assertEquals(2, response.responses().get(table).size());
  }

  @Test
  void dynamoDbFiltersAndProjects() {
    String table = createTable();
    writeItems(table, 5);

    QueryResponse response = dynamoDb.query(request -> request
        .tableName(table)
        .keyConditionExpression("pk = :pk")
        .filterExpression("#amount >= :minimum")
        .projectionExpression("sk, #amount")
        .expressionAttributeNames(Map.of("#amount", "amount"))
        .expressionAttributeValues(Map.of(":pk", AttributeValue.fromS("order"), ":minimum", AttributeValue.fromN("30")))
        .consistentRead(true));

    assertEquals(3, response.count());
    assertEquals(5, response.scannedCount());
    assertFalse(response.items().get(0).containsKey("groupKey"), "The projection returned an attribute that was not asked for");
  }

  @Test
  void dynamoDbGetsItemsInTransaction() {
    String table = createTable();
    writeItems(table, 1);
    TransactGetItem existing = TransactGetItem.builder().get(Get.builder().tableName(table).key(key("order", 1)).build()).build();
    TransactGetItem missing = TransactGetItem.builder().get(Get.builder().tableName(table).key(key("missing", 1)).build()).build();

    List<ItemResponse> responses = dynamoDb.transactGetItems(request -> request.transactItems(existing, missing)).responses();

    assertEquals(2, responses.size());
    assertTrue(responses.get(0).hasItem());
    // The documentation allows an absent item as well as an empty one for a key that does not exist
    assertTrue(responses.get(1).item().isEmpty(), "An item came back for a key that does not exist");
  }

  @Test
  void dynamoDbPaginatesQuery() {
    String table = createTable();
    writeItems(table, 25);
    Map<String, AttributeValue> values = Map.of(":pk", AttributeValue.fromS("order"));

    QueryResponse firstPage = dynamoDb.query(request -> request
        .tableName(table)
        .keyConditionExpression("pk = :pk")
        .expressionAttributeValues(values)
        .limit(10)
        .consistentRead(true));
    long allItems = dynamoDb.queryPaginator(request -> request
        .tableName(table)
        .keyConditionExpression("pk = :pk")
        .expressionAttributeValues(values)
        .limit(10)
        .consistentRead(true)).items().stream().count();

    assertEquals(10, firstPage.count());
    assertTrue(firstPage.hasLastEvaluatedKey(), "The first page did not say where the next page starts");
    assertEquals("10", firstPage.lastEvaluatedKey().get("sk").n());
    assertEquals(25, allItems);
  }

  @Test
  void dynamoDbRecordsChangesInStream() {
    String table = uniqueName("stream");
    createTable(table, true);
    String streamArn = dynamoDb.describeTable(request -> request.tableName(table)).table().latestStreamArn();
    assertNotNull(streamArn, "The table has no stream");

    dynamoDb.putItem(request -> request.tableName(table).item(item("order", 1, "g")));
    dynamoDb.putItem(request -> request.tableName(table).item(item("order", 1, "changed")));
    dynamoDb.deleteItem(request -> request.tableName(table).key(key("order", 1)));

    List<String> expected = List.of("INSERT", "MODIFY", "REMOVE");
    assertEquals(expected, await(() -> streamEvents(streamArn), expected));
  }

  @Test
  void dynamoDbRejectsDuplicateTable() {
    String table = createTable();

    assertThrows(ResourceInUseException.class, () -> createTable(table, false));
  }

  @Test
  void dynamoDbRejectsItemWithoutKey() {
    String table = createTable();

    DynamoDbException exception = assertThrows(DynamoDbException.class,
        () -> dynamoDb.putItem(request -> request.tableName(table).item(Map.of("pk", AttributeValue.fromS("order")))));

    assertEquals("ValidationException", exception.awsErrorDetails().errorCode());
  }

  @Test
  void dynamoDbRejectsKeyOfWrongType() {
    String table = createTable();
    Map<String, AttributeValue> wrongItem = Map.of("pk", AttributeValue.fromS("order"), "sk", AttributeValue.fromS("not a number"));

    DynamoDbException exception = assertThrows(DynamoDbException.class, () -> dynamoDb.putItem(request -> request.tableName(table).item(wrongItem)));

    assertEquals("ValidationException", exception.awsErrorDetails().errorCode());
  }

  @Test
  void dynamoDbRejectsMissingTable() {
    String missingTable = uniqueName("missing");

    assertThrows(ResourceNotFoundException.class, () -> dynamoDb.getItem(request -> request.tableName(missingTable).key(key("order", 1))));
  }

  @Test
  void dynamoDbRejectsReservedWordInExpression() {
    String table = createTable();

    DynamoDbException exception = assertThrows(DynamoDbException.class, () -> dynamoDb.scan(request -> request
        .tableName(table)
        .filterExpression("name = :name")
        .expressionAttributeValues(Map.of(":name", AttributeValue.fromS("x")))));

    assertEquals("ValidationException", exception.awsErrorDetails().errorCode());
  }

  @Test
  void dynamoDbRejectsUnusedExpressionValue() {
    String table = createTable();

    DynamoDbException exception = assertThrows(DynamoDbException.class, () -> dynamoDb.scan(request -> request
        .tableName(table)
        .filterExpression("groupKey = :group")
        .expressionAttributeValues(Map.of(":group", AttributeValue.fromS("g"), ":unused", AttributeValue.fromS("x")))));

    assertEquals("ValidationException", exception.awsErrorDetails().errorCode());
  }

  @Test
  void dynamoDbReportsTransactionCancellationReasons() {
    String table = createTable();
    writeItems(table, 1);
    TransactWriteItem failingCheck = TransactWriteItem.builder()
        .conditionCheck(ConditionCheck.builder().tableName(table).key(key("order", 1)).conditionExpression("attribute_not_exists(pk)").build())
        .build();
    TransactWriteItem newItem = TransactWriteItem.builder().put(Put.builder().tableName(table).item(item("new", 1, "g")).build()).build();

    TransactionCanceledException exception = assertThrows(TransactionCanceledException.class,
        () -> dynamoDb.transactWriteItems(request -> request.transactItems(failingCheck, newItem)));

    List<String> codes = exception.cancellationReasons().stream().map(CancellationReason::code).toList();
    assertEquals(List.of("ConditionalCheckFailed", "None"), codes);
  }

  @Test
  void dynamoDbRunsPartiQlStatements() {
    String table = createTable();
    dynamoDb.executeStatement(request -> request.statement("INSERT INTO \"" + table + "\" VALUE {'pk': 'order', 'sk': 1, 'groupKey': 'g'}"));

    ExecuteStatementResponse response = dynamoDb.executeStatement(request -> request
        .statement("SELECT * FROM \"" + table + "\" WHERE pk = ? AND sk = ?")
        .parameters(AttributeValue.fromS("order"), AttributeValue.fromN("1"))
        .consistentRead(true));

    assertEquals(1, response.items().size());
    assertEquals("g", response.items().get(0).get("groupKey").s());
  }

  @Test
  void dynamoDbUpdatesListsAndSets() {
    String table = createTable();
    dynamoDb.updateItem(request -> request
        .tableName(table)
        .key(key("order", 1))
        .updateExpression("SET #entries = list_append(if_not_exists(#entries, :empty), :entry), #draft = :draft ADD #tags :tags")
        .expressionAttributeNames(Map.of("#entries", "entries", "#draft", "draft", "#tags", "tags"))
        .expressionAttributeValues(Map.of(
            ":empty", AttributeValue.fromL(List.of()),
            ":entry", AttributeValue.fromL(List.of(AttributeValue.fromS("first"))),
            ":draft", AttributeValue.fromS("yes"),
            ":tags", AttributeValue.fromSs(List.of("a")))));
    dynamoDb.updateItem(request -> request
        .tableName(table)
        .key(key("order", 1))
        .updateExpression("SET #entries = list_append(#entries, :entry) REMOVE #draft ADD #tags :tags")
        .expressionAttributeNames(Map.of("#entries", "entries", "#draft", "draft", "#tags", "tags"))
        .expressionAttributeValues(Map.of(
            ":entry", AttributeValue.fromL(List.of(AttributeValue.fromS("second"))),
            ":tags", AttributeValue.fromSs(List.of("b")))));

    Map<String, AttributeValue> found = dynamoDb.getItem(request -> request.tableName(table).key(key("order", 1)).consistentRead(true)).item();

    assertEquals(List.of("first", "second"), found.get("entries").l().stream().map(AttributeValue::s).toList());
    assertEquals(List.of("a", "b"), found.get("tags").ss().stream().sorted().toList());
    assertFalse(found.containsKey("draft"));
  }
}
