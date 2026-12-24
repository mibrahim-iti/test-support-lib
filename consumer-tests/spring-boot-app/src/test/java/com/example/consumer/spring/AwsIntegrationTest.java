package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.messaging.Message;

import io.awspring.cloud.s3.S3Template;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.model.ShardIteratorType;
import software.amazon.awssdk.services.kms.KmsClient;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sfn.SfnClient;
import software.amazon.awssdk.services.sfn.model.DescribeExecutionResponse;
import software.amazon.awssdk.services.sfn.model.ExecutionStatus;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sqs.SqsAsyncClient;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.ParameterType;
import software.amazon.awssdk.services.sts.StsClient;

/**
 * The clients that Spring Cloud AWS configures reach the AWS emulator: endpoint, region and credentials all come from the library. For Cognito,
 * EventBridge, Kinesis, KMS, Lambda, Step Functions, STS and the newer client of SES, which Spring Cloud AWS does not configure, the application reads the
 * endpoint from a property and builds the client itself.
 */
@SpringBootTest
@EnableTestContainers({ContainerType.COGNITO, ContainerType.DYNAMODB, ContainerType.EVENTBRIDGE, ContainerType.KINESIS, ContainerType.KMS,
    ContainerType.LAMBDA, ContainerType.PARAMETER_STORE, ContainerType.S3, ContainerType.SECRETS_MANAGER, ContainerType.SES, ContainerType.SNS,
    ContainerType.SQS, ContainerType.STEP_FUNCTIONS, ContainerType.STS})
class AwsIntegrationTest {
  private static final String GREETING_WORKFLOW = """
      {
        "StartAt": "Greet",
        "States": {
          "Greet": {"Type": "Pass", "Result": {"greeting": "hello"}, "End": true}
        }
      }
      """;

  @Value("${cognito.endpoint}")
  private URI cognitoEndpoint;
  @Autowired
  private DynamoDbClient dynamoDb;
  @Value("${eventbridge.endpoint}")
  private URI eventBridgeEndpoint;
  @Value("${kinesis.endpoint}")
  private URI kinesisEndpoint;
  @Value("${kms.endpoint}")
  private URI kmsEndpoint;
  @Value("${lambda.endpoint}")
  private URI lambdaEndpoint;
  @Autowired
  private MailSender mailSender;
  @Autowired
  private S3Template s3Template;
  @Autowired
  private SecretsManagerClient secretsManager;
  @Autowired
  private SesClient ses;
  @Value("${ses.endpoint}")
  private URI sesEndpoint;
  @Autowired
  private SnsClient sns;
  @Autowired
  private SqsAsyncClient sqs;
  @Autowired
  private SqsTemplate sqsTemplate;
  @Autowired
  private SsmClient ssm;
  @Value("${stepfunctions.endpoint}")
  private URI stepFunctionsEndpoint;
  @Value("${sts.endpoint}")
  private URI stsEndpoint;

  @Test
  void cognitoShouldCreateAUserPool() {
    try (CognitoIdentityProviderClient cognito = CognitoIdentityProviderClient.builder().endpointOverride(cognitoEndpoint).build()) {
      assertNotNull(cognito.createUserPool(request -> request.poolName("customers")).userPool().id());
    }
  }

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
  void eventBridgeShouldDeliverAnEventToAQueue() {
    String queueUrl = sqs.createQueue(request -> request.queueName("placed-orders")).join().queueUrl();
    String queueArn = sqs.getQueueAttributes(request -> request.queueUrl(queueUrl).attributeNames(QueueAttributeName.QUEUE_ARN))
        .join()
        .attributes()
        .get(QueueAttributeName.QUEUE_ARN);
    try (EventBridgeClient eventBridge = EventBridgeClient.builder().endpointOverride(eventBridgeEndpoint).build()) {
      eventBridge.putRule(request -> request.name("placed-orders").eventPattern("{\"source\": [\"shop\"]}"));
      eventBridge.putTargets(request -> request.rule("placed-orders").targets(target -> target.id("queue").arn(queueArn)));

      eventBridge.putEvents(request -> request.entries(entry -> entry.source("shop").detailType("order placed").detail("{\"order\": \"order 1\"}")));
    }

    Optional<Message<String>> received = sqsTemplate.receive("placed-orders", String.class);
    assertTrue(received.isPresent(), "No event arrived");
    assertTrue(received.get().getPayload().contains("order 1"), "Unexpected event " + received.get().getPayload());
  }

  @Test
  void kinesisShouldReturnARecord() {
    try (KinesisClient kinesis = KinesisClient.builder().endpointOverride(kinesisEndpoint).build()) {
      kinesis.createStream(request -> request.streamName("orders").shardCount(1));
      kinesis.waiter().waitUntilStreamExists(request -> request.streamName("orders"));

      String shardId = kinesis.putRecord(request -> request.streamName("orders").partitionKey("1").data(SdkBytes.fromUtf8String("order 1"))).shardId();

      String shardIterator = kinesis.getShardIterator(request -> request
          .streamName("orders")
          .shardId(shardId)
          .shardIteratorType(ShardIteratorType.TRIM_HORIZON))
          .shardIterator();
      assertEquals("order 1", kinesis.getRecords(request -> request.shardIterator(shardIterator)).records().get(0).data().asUtf8String());
    }
  }

  @Test
  void kmsShouldDecryptWhatItEncrypted() {
    try (KmsClient kms = KmsClient.builder().endpointOverride(kmsEndpoint).build()) {
      String keyId = kms.createKey().keyMetadata().keyId();

      SdkBytes encrypted = kms.encrypt(request -> request.keyId(keyId).plaintext(SdkBytes.fromUtf8String("hello"))).ciphertextBlob();

      assertEquals("hello", kms.decrypt(request -> request.ciphertextBlob(encrypted)).plaintext().asUtf8String());
    }
  }

  @Test
  void lambdaShouldListItsFunctions() {
    try (LambdaClient lambda = LambdaClient.builder().endpointOverride(lambdaEndpoint).build()) {
      assertNotNull(lambda.listFunctions().functions());
    }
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
  void sesShouldSendAnEmail() throws IOException {
    ses.verifyEmailIdentity(request -> request.emailAddress("shop@example.com"));
    SimpleMailMessage mail = new SimpleMailMessage();
    mail.setFrom("shop@example.com");
    mail.setTo("customer@example.com");
    mail.setSubject("Your order");
    mail.setText("Order 1 is on its way");

    mailSender.send(mail);

    try (InputStream sentMails = sesEndpoint.resolve("/_aws/ses?email=shop@example.com").toURL().openStream()) {
      assertTrue(new String(sentMails.readAllBytes(), StandardCharsets.UTF_8).contains("Order 1 is on its way"), "The mail did not arrive");
    }
  }

  @Test
  void sesV2ShouldSendAnEmail() {
    try (SesV2Client sesV2 = SesV2Client.builder().endpointOverride(sesEndpoint).build()) {
      sesV2.createEmailIdentity(request -> request.emailIdentity("sender@example.com"));

      assertNotNull(sesV2.sendEmail(request -> request
          .fromEmailAddress("sender@example.com")
          .destination(destination -> destination.toAddresses("receiver@example.com"))
          .content(content -> content.simple(message -> message
              .subject(subject -> subject.data("Greeting"))
              .body(body -> body.text(text -> text.data("hello"))))))
          .messageId());
    }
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

  @Test
  @Timeout(30)
  void stepFunctionsShouldRunAStateMachine() throws InterruptedException {
    try (SfnClient stepFunctions = SfnClient.builder().endpointOverride(stepFunctionsEndpoint).build()) {
      String stateMachineArn = stepFunctions.createStateMachine(request -> request
          .name("greeting")
          .roleArn("arn:aws:iam::000000000000:role/greeting")
          .definition(GREETING_WORKFLOW))
          .stateMachineArn();

      String executionArn = stepFunctions.startExecution(request -> request.stateMachineArn(stateMachineArn)).executionArn();

      // The state machine runs in the background
      DescribeExecutionResponse execution = stepFunctions.describeExecution(request -> request.executionArn(executionArn));
      while (execution.status() == ExecutionStatus.RUNNING) {
        Thread.sleep(100);
        execution = stepFunctions.describeExecution(request -> request.executionArn(executionArn));
      }
      assertEquals(ExecutionStatus.SUCCEEDED, execution.status());
      assertTrue(execution.output().contains("hello"), "Unexpected output " + execution.output());
    }
  }

  @Test
  void stsShouldKnowTheCaller() {
    try (StsClient sts = StsClient.builder().endpointOverride(stsEndpoint).build()) {
      assertTrue(sts.getCallerIdentity().account().matches("\\d{12}"));
    }
  }
}
