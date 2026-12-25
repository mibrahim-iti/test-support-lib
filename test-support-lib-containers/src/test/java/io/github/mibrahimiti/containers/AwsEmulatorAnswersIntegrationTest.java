package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.MessageActionType;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;
import software.amazon.awssdk.services.eventbridge.model.Target;
import software.amazon.awssdk.services.iam.IamClient;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.model.ShardIteratorType;
import software.amazon.awssdk.services.kms.KmsClient;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sfn.SfnClient;
import software.amazon.awssdk.services.sfn.model.DescribeExecutionResponse;
import software.amazon.awssdk.services.sfn.model.ExecutionStatus;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.services.sts.StsClient;

/**
 * AWS clients reach the emulator the way an application does: they take the credentials and the region from the system properties the library sets, and only
 * the endpoint from the container.
 */
@EnableTestContainers({ContainerType.COGNITO, ContainerType.EVENTBRIDGE, ContainerType.KINESIS, ContainerType.KMS, ContainerType.LAMBDA, ContainerType.S3,
    ContainerType.SES, ContainerType.SQS, ContainerType.STEP_FUNCTIONS, ContainerType.STS})
class AwsEmulatorAnswersIntegrationTest {
  private static final String GREETING_WORKFLOW = """
      {
        "StartAt": "Greet",
        "States": {
          "Greet": {"Type": "Pass", "Result": {"greeting": "hello"}, "End": true}
        }
      }
      """;
  private static final String LAMBDA_MAY_ASSUME_THE_ROLE = """
      {
        "Version": "2012-10-17",
        "Statement": [
          {"Effect": "Allow", "Principal": {"Service": "lambda.amazonaws.com"}, "Action": "sts:AssumeRole"}
        ]
      }
      """;

  private static byte[] zippedFunction() {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
      zip.putNextEntry(new ZipEntry("index.py"));
      zip.write("def handler(event, context):\n    return event\n".getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return bytes.toByteArray();
  }

  @Test
  void shouldCreateAUserInAUserPool() {
    try (CognitoIdentityProviderClient cognito = CognitoIdentityProviderClient.builder()
        .endpointOverride(ContainerRegistry.getCognito().getEndpoint())
        .build()) {
      String userPoolId = cognito.createUserPool(request -> request.poolName("customers")).userPool().id();

      cognito.adminCreateUser(request -> request.userPoolId(userPoolId).username("jane").messageAction(MessageActionType.SUPPRESS));

      assertEquals("jane", cognito.adminGetUser(request -> request.userPoolId(userPoolId).username("jane")).username());
    }
  }

  @Test
  void shouldDecryptWhatItEncrypted() {
    try (KmsClient kms = KmsClient.builder().endpointOverride(ContainerRegistry.getKms().getEndpoint()).build()) {
      String keyId = kms.createKey().keyMetadata().keyId();

      SdkBytes encrypted = kms.encrypt(request -> request.keyId(keyId).plaintext(SdkBytes.fromUtf8String("hello"))).ciphertextBlob();

      assertNotEquals(SdkBytes.fromUtf8String("hello"), encrypted);
      assertEquals("hello", kms.decrypt(request -> request.ciphertextBlob(encrypted)).plaintext().asUtf8String());
    }
  }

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
  void shouldDeliverAnEventToAQueue() {
    try (EventBridgeClient eventBridge = EventBridgeClient.builder().endpointOverride(ContainerRegistry.getEventBridge().getEndpoint()).build();
        SqsClient sqs = SqsClient.builder().endpointOverride(ContainerRegistry.getSqs().getEndpoint()).build()) {
      String queueUrl = sqs.createQueue(request -> request.queueName("placed-orders")).queueUrl();
      String queueArn = sqs.getQueueAttributes(request -> request.queueUrl(queueUrl).attributeNames(QueueAttributeName.QUEUE_ARN))
          .attributes()
          .get(QueueAttributeName.QUEUE_ARN);
      eventBridge.putRule(request -> request.name("placed-orders").eventPattern("{\"source\": [\"shop\"]}"));
      eventBridge.putTargets(request -> request.rule("placed-orders").targets(Target.builder().id("queue").arn(queueArn).build()));

      PutEventsRequestEntry event = PutEventsRequestEntry.builder().source("shop").detailType("order placed").detail("{\"order\": \"order 1\"}").build();
      eventBridge.putEvents(request -> request.entries(event));

      List<Message> messages = sqs.receiveMessage(request -> request.queueUrl(queueUrl).waitTimeSeconds(5)).messages();
      assertEquals(1, messages.size());
      assertTrue(messages.get(0).body().contains("order 1"), "Unexpected message " + messages.get(0).body());
    }
  }

  @Test
  void shouldKnowTheCaller() {
    try (StsClient sts = StsClient.builder().endpointOverride(ContainerRegistry.getSts().getEndpoint()).build()) {
      String account = sts.getCallerIdentity().account();

      assertTrue(account.matches("\\d{12}"), "Unexpected account " + account);
    }
  }

  @Test
  void shouldReadARecordFromAStream() {
    try (KinesisClient kinesis = KinesisClient.builder().endpointOverride(ContainerRegistry.getKinesis().getEndpoint()).build()) {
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
  @Timeout(30)
  void shouldRunAStateMachine() throws InterruptedException {
    try (SfnClient stepFunctions = SfnClient.builder().endpointOverride(ContainerRegistry.getStepFunctions().getEndpoint()).build()) {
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
  void shouldSendAnEmail() {
    try (SesV2Client ses = SesV2Client.builder().endpointOverride(ContainerRegistry.getSes().getEndpoint()).build()) {
      ses.createEmailIdentity(request -> request.emailIdentity("sender@example.com"));

      String messageId = ses.sendEmail(request -> request
          .fromEmailAddress("sender@example.com")
          .destination(destination -> destination.toAddresses("receiver@example.com"))
          .content(content -> content.simple(message -> message
              .subject(subject -> subject.data("Greeting"))
              .body(body -> body.text(text -> text.data("hello"))))))
          .messageId();

      assertFalse(messageId.isBlank(), "The message has no id");
    }
  }

  @Test
  void shouldStoreAFunction() {
    // The role is created through the same emulator; IAM is not a container type of its own
    try (IamClient iam = IamClient.builder().endpointOverride(ContainerRegistry.getLambda().getEndpoint()).build();
        LambdaClient lambda = LambdaClient.builder().endpointOverride(ContainerRegistry.getLambda().getEndpoint()).build()) {
      String roleArn = iam.createRole(request -> request.roleName("echo-role").assumeRolePolicyDocument(LAMBDA_MAY_ASSUME_THE_ROLE)).role().arn();

      lambda.createFunction(request -> request
          .functionName("echo")
          .runtime("python3.12")
          .role(roleArn)
          .handler("index.handler")
          .code(code -> code.zipFile(SdkBytes.fromByteArray(zippedFunction()))));

      assertEquals("index.handler", lambda.getFunction(request -> request.functionName("echo")).configuration().handler());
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
