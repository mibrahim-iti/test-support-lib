package com.testing.containers.comparison;

import static com.testing.containers.comparison.AwsBackend.uniqueName;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.InvalidRequestException;
import software.amazon.awssdk.services.secretsmanager.model.ResourceExistsException;
import software.amazon.awssdk.services.secretsmanager.model.ResourceNotFoundException;
import software.amazon.awssdk.services.secretsmanager.model.SecretsManagerException;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.Parameter;
import software.amazon.awssdk.services.ssm.model.ParameterAlreadyExistsException;
import software.amazon.awssdk.services.ssm.model.ParameterNotFoundException;
import software.amazon.awssdk.services.ssm.model.ParameterType;

/**
 * Secrets Manager and Parameter Store, the two places a service reads its configuration from at startup.
 */
@EnabledIfSystemProperty(named = "aws.backend", matches = ".+")
class AwsBackendConfigurationTest {
  private static SecretsManagerClient secrets;
  private static SsmClient ssm;

  @BeforeAll
  static void connect() {
    secrets = AwsBackend.secretsManager();
    ssm = AwsBackend.ssm();
  }

  private static void putParameter(String name, String value) {
    ssm.putParameter(request -> request.name(name).value(value).type(ParameterType.STRING));
  }

  private static List<String> valuesByPath(String path, boolean recursive) {
    return ssm.getParametersByPath(request -> request.path(path).recursive(recursive)).parameters().stream().map(Parameter::value).sorted().toList();
  }

  @Test
  void parameterStoreDecryptsSecureString() {
    String name = "/" + uniqueName("secure") + "/password";
    ssm.putParameter(request -> request.name(name).value("s3cret").type(ParameterType.SECURE_STRING));

    Parameter decrypted = ssm.getParameter(request -> request.name(name).withDecryption(true)).parameter();

    assertEquals("s3cret", decrypted.value());
    assertEquals(ParameterType.SECURE_STRING, decrypted.type());
  }

  @Test
  void parameterStoreOverwritesOnlyWhenAsked() {
    String name = "/" + uniqueName("overwrite") + "/value";
    putParameter(name, "first");

    assertThrows(ParameterAlreadyExistsException.class, () -> putParameter(name, "second"));
    assertEquals(2L, ssm.putParameter(request -> request.name(name).value("second").type(ParameterType.STRING).overwrite(true)).version());
    assertEquals("second", ssm.getParameter(request -> request.name(name)).parameter().value());
  }

  @Test
  void parameterStoreReadsParametersByPath() {
    String root = "/" + uniqueName("application");
    putParameter(root + "/database/url", "jdbc:postgresql://localhost/app");
    putParameter(root + "/database/user", "app");
    putParameter(root + "/feature", "on");

    assertEquals(List.of("app", "jdbc:postgresql://localhost/app", "on"), valuesByPath(root, true));
    assertEquals(List.of("on"), valuesByPath(root, false));
    assertEquals(List.of("app", "jdbc:postgresql://localhost/app"), valuesByPath(root + "/database", false));
  }

  @Test
  void parameterStoreRejectsMissingParameter() {
    String name = "/" + uniqueName("missing") + "/value";

    assertThrows(ParameterNotFoundException.class, () -> ssm.getParameter(request -> request.name(name)));
  }

  @Test
  void secretsCreatesAndReadsSecret() {
    String name = uniqueName("secret");
    String arn = secrets.createSecret(request -> request.name(name).secretString("{\"password\":\"first\"}")).arn();

    assertEquals("{\"password\":\"first\"}", secrets.getSecretValue(request -> request.secretId(name)).secretString());
    assertEquals("{\"password\":\"first\"}", secrets.getSecretValue(request -> request.secretId(arn)).secretString());
  }

  @Test
  void secretsDeletesSecretAtOnce() {
    String name = uniqueName("deleted");
    secrets.createSecret(request -> request.name(name).secretString("gone soon"));

    secrets.deleteSecret(request -> request.secretId(name).forceDeleteWithoutRecovery(true));

    // AWS removes the secret in the background: until then it reports the secret as marked for deletion, afterwards as not found
    SecretsManagerException rejected = assertThrows(SecretsManagerException.class, () -> secrets.getSecretValue(request -> request.secretId(name)));
    assertTrue(rejected instanceof ResourceNotFoundException || rejected instanceof InvalidRequestException, "Unexpected error " + rejected);
  }

  @Test
  void secretsKeepsPreviousVersion() {
    String name = uniqueName("rotated");
    secrets.createSecret(request -> request.name(name).secretString("first"));

    secrets.putSecretValue(request -> request.secretId(name).secretString("second"));

    assertEquals("second", secrets.getSecretValue(request -> request.secretId(name)).secretString());
    assertEquals("first", secrets.getSecretValue(request -> request.secretId(name).versionStage("AWSPREVIOUS")).secretString());
  }

  @Test
  void secretsRejectsDuplicateName() {
    String name = uniqueName("duplicate");
    secrets.createSecret(request -> request.name(name).secretString("first"));

    assertThrows(ResourceExistsException.class, () -> secrets.createSecret(request -> request.name(name).secretString("second")));
  }

  @Test
  void secretsRejectsMissingSecret() {
    String name = uniqueName("missing");

    assertThrows(ResourceNotFoundException.class, () -> secrets.getSecretValue(request -> request.secretId(name)));
  }
}
