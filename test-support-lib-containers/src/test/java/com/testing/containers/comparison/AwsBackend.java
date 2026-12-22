package com.testing.containers.comparison;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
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
import software.amazon.awssdk.awscore.client.builder.AwsClientBuilder;
import software.amazon.awssdk.awscore.client.builder.AwsSyncClientBuilder;
import software.amazon.awssdk.http.HttpExecuteRequest;
import software.amazon.awssdk.http.HttpExecuteResponse;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.SdkHttpConfigurationOption;
import software.amazon.awssdk.http.SdkHttpMethod;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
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
import software.amazon.awssdk.services.iam.IamClient;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.utils.AttributeMap;

/**
 * The AWS emulator under comparison and the helpers the comparison tests share. The emulator is either started from the image in the system property
 * {@code aws.backend.image}, or it already runs at the address in {@code aws.backend.endpoint}. It starts once and serves every test class of the run.
 */
final class AwsBackend {
  static final String GSI_NAME = "by-group";
  private static final int GATEWAY_PORT = 4566;
  private static CognitoIdentityProviderClient cognito;
  private static AwsCredentialsProvider credentials;
  private static DynamoDbClient dynamoDb;
  private static DynamoDbStreamsClient dynamoDbStreams;
  private static URI endpointUri;
  private static SdkHttpClient httpClient;
  private static IamClient iam;
  private static LambdaClient lambda;
  private static S3Client s3;
  private static S3Presigner s3Presigner;
  private static SecretsManagerClient secretsManager;
  private static SesV2Client sesV2;
  private static SnsClient sns;
  private static SqsClient sqs;
  private static SsmClient ssm;
  private static StsClient sts;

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

  static synchronized CognitoIdentityProviderClient cognito() {
    start();
    return cognito;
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

  /**
   * Reads an address with the HTTP client of the AWS clients, which also accepts the certificate of an emulator that serves HTTPS.
   *
   * @return the status code, a space and the body
   */
  static synchronized String httpGet(URI uri) {
    start();
    HttpExecuteRequest request = HttpExecuteRequest.builder().request(SdkHttpRequest.builder().uri(uri).method(SdkHttpMethod.GET).build()).build();
    try {
      HttpExecuteResponse response = httpClient.prepareRequest(request).call();
      try (InputStream body = response.responseBody().orElseThrow()) {
        return response.httpResponse().statusCode() + " " + new String(body.readAllBytes(), StandardCharsets.UTF_8);
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static synchronized IamClient iam() {
    start();
    return iam;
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

  static synchronized LambdaClient lambda() {
    start();
    return lambda;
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

  static synchronized S3Client s3() {
    start();
    return s3;
  }

  static synchronized S3Presigner s3Presigner() {
    start();
    return s3Presigner;
  }

  static synchronized SecretsManagerClient secretsManager() {
    start();
    return secretsManager;
  }

  static synchronized SesV2Client sesV2() {
    start();
    return sesV2;
  }

  static synchronized SnsClient sns() {
    start();
    return sns;
  }

  static synchronized SqsClient sqs() {
    start();
    return sqs;
  }

  static synchronized SsmClient ssm() {
    start();
    return ssm;
  }

  static synchronized StsClient sts() {
    start();
    return sts;
  }

  static String uniqueName(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
  }

  private static <B extends AwsClientBuilder<B, C> & AwsSyncClientBuilder<B, C>, C> C client(B builder) {
    return builder.endpointOverride(endpointUri).region(Region.US_EAST_1).credentialsProvider(credentials).httpClient(httpClient).build();
  }

  private static void start() {
    if (dynamoDb != null) {
      return;
    }

    String endpoint = System.getProperty("aws.backend.endpoint", "");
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
    httpClient = ApacheHttpClient.builder()
        .buildWithDefaults(AttributeMap.builder().put(SdkHttpConfigurationOption.TRUST_ALL_CERTIFICATES, Boolean.TRUE).build());
    endpointUri = URI.create(endpoint);
    cognito = client(CognitoIdentityProviderClient.builder());
    dynamoDbStreams = client(DynamoDbStreamsClient.builder());
    iam = client(IamClient.builder());
    lambda = client(LambdaClient.builder());
    // The address of an emulator has no room for the bucket name, so the bucket goes into the path
    s3 = client(S3Client.builder().forcePathStyle(true));
    s3Presigner = S3Presigner.builder()
        .endpointOverride(endpointUri)
        .region(Region.US_EAST_1)
        .credentialsProvider(credentials)
        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
        .build();
    secretsManager = client(SecretsManagerClient.builder());
    sesV2 = client(SesV2Client.builder());
    sns = client(SnsClient.builder());
    sqs = client(SqsClient.builder());
    ssm = client(SsmClient.builder());
    sts = client(StsClient.builder());
    // Assigned last, because it marks the emulator as started
    dynamoDb = client(DynamoDbClient.builder());
  }

  private static void writeStartupMillis(long startupMillis) {
    try {
      Files.writeString(Path.of("target", "aws-backend-startup-millis.txt"), String.valueOf(startupMillis));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
