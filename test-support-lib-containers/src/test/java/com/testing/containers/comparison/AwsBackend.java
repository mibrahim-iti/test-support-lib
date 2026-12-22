package com.testing.containers.comparison;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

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
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.dynamodb.model.StreamSpecification;
import software.amazon.awssdk.services.dynamodb.model.StreamViewType;
import software.amazon.awssdk.services.dynamodb.streams.DynamoDbStreamsClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.utils.AttributeMap;

/**
 * The AWS emulator under comparison and the helpers the comparison tests share. The emulator is either started from the image in the system property
 * {@code aws.backend.image}, or it already runs at the address in {@code aws.backend.endpoint}. It starts once and serves every test class of the run.
 */
final class AwsBackend {
  static final String GSI_NAME = "by-group";
  private static final int GATEWAY_PORT = 4566;
  private static DynamoDbClient dynamoDb;
  private static DynamoDbStreamsClient dynamoDbStreams;
  private static SqsClient sqs;

  private AwsBackend() {
  }

  static <T> T await(Supplier<T> supplier, T expected) {
    T actual = supplier.get();
    for (int attempt = 0; attempt < 20 && !expected.equals(actual); attempt++) {
      pause(Duration.ofMillis(500));
      actual = supplier.get();
    }
    return actual;
  }

  static String createQueue(String prefix) {
    return sqs().createQueue(request -> request.queueName(uniqueName(prefix))).queueUrl();
  }

  static String createQueue(String prefix, Map<QueueAttributeName, String> attributes) {
    return sqs().createQueue(request -> request.queueName(uniqueName(prefix)).attributes(attributes)).queueUrl();
  }

  static String createTable() {
    String tableName = uniqueName("items");
    createTable(tableName, false);
    return tableName;
  }

  static void createTable(String tableName, boolean withStream) {
    CreateTableRequest.Builder table = CreateTableRequest.builder()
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
            .build());
    if (withStream) {
      table.streamSpecification(StreamSpecification.builder().streamEnabled(true).streamViewType(StreamViewType.NEW_AND_OLD_IMAGES).build());
    }
    dynamoDb().createTable(table.build());
    dynamoDb().waiter().waitUntilTableExists(request -> request.tableName(tableName));
  }

  static synchronized DynamoDbClient dynamoDb() {
    start();
    return dynamoDb;
  }

  static synchronized DynamoDbStreamsClient dynamoDbStreams() {
    start();
    return dynamoDbStreams;
  }

  static Map<String, AttributeValue> item(String pk, int sk, String groupKey) {
    return Map.of("pk", AttributeValue.fromS(pk), "sk", AttributeValue.fromN(String.valueOf(sk)), "groupKey", AttributeValue.fromS(groupKey));
  }

  static boolean itemExists(String table, Map<String, AttributeValue> key) {
    return dynamoDb().getItem(request -> request.tableName(table).key(key).consistentRead(true)).hasItem();
  }

  static Map<String, AttributeValue> key(String pk, int sk) {
    return Map.of("pk", AttributeValue.fromS(pk), "sk", AttributeValue.fromN(String.valueOf(sk)));
  }

  static void pause(Duration duration) {
    try {
      Thread.sleep(duration.toMillis());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  static String queueArn(String queueUrl) {
    return queueAttribute(queueUrl, QueueAttributeName.QUEUE_ARN);
  }

  static String queueAttribute(String queueUrl, QueueAttributeName name) {
    return sqs().getQueueAttributes(request -> request.queueUrl(queueUrl).attributeNames(name)).attributes().get(name);
  }

  static List<Message> receive(String queueUrl, int waitSeconds) {
    return sqs().receiveMessage(request -> request
        .queueUrl(queueUrl)
        .maxNumberOfMessages(10)
        .waitTimeSeconds(waitSeconds)
        .messageAttributeNames("All")).messages();
  }

  static synchronized SqsClient sqs() {
    start();
    return sqs;
  }

  static String uniqueName(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
  }

  private static void start() {
    if (dynamoDb != null) {
      return;
    }

    String endpoint = System.getProperty("aws.backend.endpoint", "");
    AwsCredentialsProvider credentials;
    long startedAt = System.nanoTime();

    if (endpoint.isBlank()) {
      // The container is not stopped here: it serves every test class of the run and Testcontainers removes it when the JVM ends
      GenericContainer<?> container = new GenericContainer<>(DockerImageName.parse(System.getProperty("aws.backend.image")))
          .withExposedPorts(GATEWAY_PORT)
          .waitingFor(Wait.forHttp("/_localstack/health").forPort(GATEWAY_PORT).forStatusCode(200).withStartupTimeout(Duration.ofMinutes(2)));
      container.start();
      endpoint = "http://" + container.getHost() + ":" + container.getMappedPort(GATEWAY_PORT);
      credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"));
    } else {
      // An emulator that runs outside the tests announces its credentials through the usual AWS environment variables and files
      credentials = DefaultCredentialsProvider.builder().build();
    }
    writeStartupMillis(Duration.ofNanos(System.nanoTime() - startedAt).toMillis());

    // One of the emulators serves HTTPS with a certificate of its own, which is acceptable for a comparison on the local machine
    SdkHttpClient httpClient = ApacheHttpClient.builder()
        .buildWithDefaults(AttributeMap.builder().put(SdkHttpConfigurationOption.TRUST_ALL_CERTIFICATES, Boolean.TRUE).build());
    URI endpointUri = URI.create(endpoint);
    dynamoDb = DynamoDbClient.builder().endpointOverride(endpointUri).region(Region.US_EAST_1).credentialsProvider(credentials).httpClient(httpClient).build();
    dynamoDbStreams = DynamoDbStreamsClient.builder()
        .endpointOverride(endpointUri)
        .region(Region.US_EAST_1)
        .credentialsProvider(credentials)
        .httpClient(httpClient)
        .build();
    sqs = SqsClient.builder().endpointOverride(endpointUri).region(Region.US_EAST_1).credentialsProvider(credentials).httpClient(httpClient).build();
  }

  private static void writeStartupMillis(long startupMillis) {
    try {
      Files.writeString(Path.of("target", "aws-backend-startup-millis.txt"), String.valueOf(startupMillis));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
