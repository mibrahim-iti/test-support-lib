package com.testing.containers.comparison;

import static com.testing.containers.comparison.AwsBackend.uniqueName;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthFlowType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.ExplicitAuthFlowsType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.MessageActionType;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.sts.model.Credentials;

/**
 * A first look at the other services the applications call: STS, SES, Cognito and Lambda. Each gets one or two typical operations, which shows whether
 * the emulator knows the service at all. Running a Lambda function is left out, because it needs a container runtime inside the emulator.
 */
@EnabledIfSystemProperty(named = "aws.backend", matches = ".+")
class AwsBackendOtherServicesTest {
  private static final String LAMBDA_PRINCIPAL = "\"Service\":\"lambda.amazonaws.com\"";

  /**
   * @param principal who may assume the role, as the content of the principal element of the trust policy
   */
  private static String createRole(String principal) {
    String trustPolicy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\",\"Principal\":{" + principal + "},\"Action\":\"sts:AssumeRole\"}]}";
    return AwsBackend.iam().createRole(request -> request.roleName(uniqueName("role")).assumeRolePolicyDocument(trustPolicy)).role().arn();
  }

  private static String createUserPool(CognitoIdentityProviderClient cognito) {
    return cognito.createUserPool(request -> request.poolName(uniqueName("pool"))).userPool().id();
  }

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
  void cognitoCreatesUserPoolAndUser() {
    CognitoIdentityProviderClient cognito = AwsBackend.cognito();
    String userPoolId = createUserPool(cognito);

    cognito.adminCreateUser(request -> request
        .userPoolId(userPoolId)
        .username("jane")
        .userAttributes(AttributeType.builder().name("email").value("jane@example.com").build())
        .messageAction(MessageActionType.SUPPRESS));

    assertEquals("jane", cognito.adminGetUser(request -> request.userPoolId(userPoolId).username("jane")).username());
    assertEquals(1, cognito.listUsers(request -> request.userPoolId(userPoolId)).users().size());
  }

  @Test
  void cognitoSignsUserIn() {
    CognitoIdentityProviderClient cognito = AwsBackend.cognito();
    String userPoolId = createUserPool(cognito);
    String clientId = cognito.createUserPoolClient(request -> request
        .userPoolId(userPoolId)
        .clientName("comparison")
        .explicitAuthFlows(ExplicitAuthFlowsType.ALLOW_ADMIN_USER_PASSWORD_AUTH, ExplicitAuthFlowsType.ALLOW_REFRESH_TOKEN_AUTH)).userPoolClient().clientId();
    cognito.adminCreateUser(request -> request.userPoolId(userPoolId).username("john").messageAction(MessageActionType.SUPPRESS));
    cognito.adminSetUserPassword(request -> request.userPoolId(userPoolId).username("john").password("Comparison-2026!").permanent(true));

    String accessToken = cognito.adminInitiateAuth(request -> request
        .userPoolId(userPoolId)
        .clientId(clientId)
        .authFlow(AuthFlowType.ADMIN_USER_PASSWORD_AUTH)
        .authParameters(Map.of("USERNAME", "john", "PASSWORD", "Comparison-2026!"))).authenticationResult().accessToken();

    assertNotNull(accessToken);
    assertEquals(3, accessToken.split("\\.").length, "The access token is not a signed token of three parts");
  }

  @Test
  void lambdaCreatesAndDescribesFunction() {
    LambdaClient lambda = AwsBackend.lambda();
    String functionName = uniqueName("function");
    String roleArn = createRole(LAMBDA_PRINCIPAL);

    lambda.createFunction(request -> request
        .functionName(functionName)
        .runtime("python3.12")
        .role(roleArn)
        .handler("index.handler")
        .code(code -> code.zipFile(SdkBytes.fromByteArray(zippedFunction()))));

    assertEquals("index.handler", lambda.getFunction(request -> request.functionName(functionName)).configuration().handler());
    assertTrue(lambda.listFunctions().functions().stream().anyMatch(function -> functionName.equals(function.functionName())), "The function is not listed");
  }

  @Test
  void sesSendsEmail() {
    AwsBackend.sesV2().createEmailIdentity(request -> request.emailIdentity("sender@example.com"));

    String messageId = AwsBackend.sesV2().sendEmail(request -> request
        .fromEmailAddress("sender@example.com")
        .destination(destination -> destination.toAddresses("receiver@example.com"))
        .content(content -> content.simple(message -> message
            .subject(subject -> subject.data("Comparison"))
            .body(body -> body.text(text -> text.data("Sent by the comparison"))))))
        .messageId();

    assertNotNull(messageId);
    assertFalse(messageId.isBlank(), "The message has no id");
  }

  @Test
  void stsAssumesRole() {
    // As on AWS, the role has to name the caller as someone who may assume it
    String roleArn = createRole("\"AWS\":\"" + AwsBackend.sts().getCallerIdentity().arn() + "\"");

    Credentials credentials = AwsBackend.sts().assumeRole(request -> request.roleArn(roleArn).roleSessionName("comparison")).credentials();

    assertNotNull(credentials.accessKeyId());
    assertNotNull(credentials.secretAccessKey());
    assertNotNull(credentials.sessionToken());
  }

  @Test
  void stsReturnsCallerIdentity() {
    String account = AwsBackend.sts().getCallerIdentity().account();

    assertNotNull(account);
    assertTrue(account.matches("\\d{12}"), "Unexpected account " + account);
  }
}
