package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.customizers.TestContainersPropertyBuilder;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The AWS services share one emulator container, and each enabled service gets its own properties that point at it.
 */
@EnableTestContainers({ContainerType.PARAMETER_STORE, ContainerType.S3, ContainerType.SECRETS_MANAGER, ContainerType.SNS})
class AwsServicesIntegrationTest {
  @Test
  void shouldAnnounceEachEnabledServiceToSpring() {
    String endpoint = ContainerRegistry.getS3().getEndpoint().toString();
    Map<String, Object> properties = TestContainersPropertyBuilder.buildProperties(RunningContainers.enabledTypes(), new MockEnvironment());

    for (String service : new String[] {"parameterstore", "s3", "secretsmanager", "sns"}) {
      assertEquals(endpoint, System.getProperty("spring.cloud.aws." + service + ".endpoint"));
      assertEquals(endpoint, properties.get(service + ".endpoint"));
      assertEquals("us-east-1", properties.get(service + ".region"));
    }
    assertEquals("true", System.getProperty("spring.cloud.aws.s3.path-style-access-enabled"));
    assertEquals("true", properties.get("spring.cloud.aws.s3.path-style-access-enabled"));
  }

  @Test
  void shouldAnnounceTheCredentialsAndTheRegion() {
    Map<String, Object> properties = TestContainersPropertyBuilder.buildProperties(RunningContainers.enabledTypes(), new MockEnvironment());
    Map<String, String> expected = Map.of(
        "spring.cloud.aws.credentials.access-key", "test",
        "spring.cloud.aws.credentials.secret-key", "test",
        "spring.cloud.aws.region.static", "us-east-1",
        "aws.accessKeyId", "test",
        "aws.secretAccessKey", "test",
        "aws.secretKey", "test",
        "aws.region", "us-east-1");

    expected.forEach((name, value) -> {
      assertEquals(value, System.getProperty(name), name);
      assertEquals(value, properties.get(name), name);
    });
  }

  @Test
  void shouldLeaveOtherServicesDisabled() {
    assertFalse(ContainerRegistry.isEnabled(ContainerType.SQS));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.DYNAMODB));
    assertFalse(TestContainersPropertyBuilder.buildProperties(RunningContainers.enabledTypes(), new MockEnvironment()).containsKey("sqs.endpoint"));
  }

  @Test
  void shouldTellAContextOnlyAboutTheContainersItWasBuiltFor() {
    Map<String, Object> properties = TestContainersPropertyBuilder.buildProperties(EnumSet.of(ContainerType.S3), new MockEnvironment());

    assertTrue(properties.containsKey("s3.endpoint"));
    assertFalse(properties.containsKey("sns.endpoint"), "SNS runs for this class, and the context was not built for it");
  }

  @Test
  void shouldServeEveryServiceFromOneRunningEmulator() {
    AwsEmulatorContainer emulator = ContainerRegistry.getS3();

    assertTrue(emulator.isRunning());
    assertSame(emulator, ContainerRegistry.getParameterStore());
    assertSame(emulator, ContainerRegistry.getSecretsManager());
    assertSame(emulator, ContainerRegistry.getSns());
  }
}
