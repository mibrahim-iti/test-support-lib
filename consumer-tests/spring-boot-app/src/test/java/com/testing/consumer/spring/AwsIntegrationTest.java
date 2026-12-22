package com.testing.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.Message;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;

import io.awspring.cloud.s3.S3Template;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.ParameterType;

/**
 * The clients that Spring Cloud AWS configures reach the AWS emulator: endpoint, region and credentials all come from the library.
 */
@SpringBootTest
@EnableTestContainers({ContainerType.DYNAMODB, ContainerType.PARAMETER_STORE, ContainerType.S3, ContainerType.SECRETS_MANAGER, ContainerType.SNS,
    ContainerType.SQS})
class AwsIntegrationTest {
  @Autowired
  private DynamoDbClient dynamoDb;
  @Autowired
  private S3Template s3Template;
  @Autowired
  private SecretsManagerClient secretsManager;
  @Autowired
  private SnsClient sns;
  @Autowired
  private SqsTemplate sqsTemplate;
  @Autowired
  private SsmClient ssm;

  @Test
  void dynamoDbShouldStoreAndReadAnItem() {
    dynamoDb.createTable(request -> request
        .tableName("orders")
        .billingMode(BillingMode.PAY_PER_REQUEST)
        .keySchema(KeySchemaElement.builder().attributeName("id").keyType(KeyType.HASH).build())
        .attributeDefinitions(AttributeDefinition.builder().attributeName("id").attributeType(ScalarAttributeType.S).build()));
    dynamoDb.waiter().waitUntilTableExists(request -> request.tableName("orders"));
    Map<String, AttributeValue> key = Map.of("id", AttributeValue.fromS("1"));

    dynamoDb.putItem(request -> request.tableName("orders").item(Map.of("id", AttributeValue.fromS("1"), "state", AttributeValue.fromS("new"))));

    assertEquals("new", dynamoDb.getItem(request -> request.tableName("orders").key(key).consistentRead(true)).item().get("state").s());
  }

  @Test
  void parameterStoreShouldStoreAndReadAParameter() {
    ssm.putParameter(request -> request.name("/consumer/feature").value("on").type(ParameterType.STRING));

    assertEquals("on", ssm.getParameter(request -> request.name("/consumer/feature")).parameter().value());
  }

  @Test
  void s3ShouldStoreAndReadAnObject() throws IOException {
    s3Template.createBucket("documents");

    s3Template.upload("documents", "greeting.txt", new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));

    assertEquals("hello", s3Template.download("documents", "greeting.txt").getContentAsString(StandardCharsets.UTF_8));
  }

  @Test
  void secretsManagerShouldStoreAndReadASecret() {
    secretsManager.createSecret(request -> request.name("consumer/password").secretString("s3cret"));

    assertEquals("s3cret", secretsManager.getSecretValue(request -> request.secretId("consumer/password")).secretString());
  }

  @Test
  void snsShouldAcceptAMessage() {
    String topicArn = sns.createTopic(request -> request.name("events")).topicArn();

    assertNotNull(sns.publish(request -> request.topicArn(topicArn).message("something happened")).messageId());
  }

  @Test
  void sqsShouldDeliverAMessage() {
    sqsTemplate.send("orders", "order 1");

    Optional<Message<String>> received = sqsTemplate.receive("orders", String.class);

    assertTrue(received.isPresent(), "No message arrived");
    assertEquals("order 1", received.get().getPayload());
  }
}
