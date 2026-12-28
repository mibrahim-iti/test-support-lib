package io.github.mibrahimiti.containers.registry;

import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mariadb.MariaDBContainer;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.exceptions.ContainerNotEnabledException;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Gives a test the containers it has enabled, and their addresses. It only answers; starting and stopping is the work of the library.
 */
public final class ContainerRegistry {
  private ContainerRegistry() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The container of the given type.
   *
   * @throws ContainerNotEnabledException when the test did not enable it
   */
  public static GenericContainer<?> get(ContainerType containerType) {
    Assert.notNull(containerType, "containerType must not be null");

    if (!isEnabled(containerType)) {
      throw new ContainerNotEnabledException(containerType.getName() + " container is not enabled");
    }
    return RunningContainers.find(containerType)
        .orElseThrow(() -> new ContainerNotEnabledException(containerType.getName() + " container is registered as enabled but not found"));
  }

  public static ArtemisContainer getArtemis() {
    return (ArtemisContainer) get(ContainerType.ARTEMIS);
  }

  /**
   * The emulator that serves the given AWS service. Every AWS service is served by the same emulator.
   *
   * @throws IllegalArgumentException when the type is not an AWS service
   */
  public static AwsEmulatorContainer getAwsEmulator(ContainerType awsService) {
    Assert.notNull(awsService, "awsService must not be null");

    if (!awsService.isAwsService()) {
      throw new IllegalArgumentException(awsService.getName() + " is not an AWS service");
    }
    return (AwsEmulatorContainer) get(awsService);
  }

  public static AwsEmulatorContainer getCognito() {
    return getAwsEmulator(ContainerType.COGNITO);
  }

  public static AwsEmulatorContainer getDynamoDb() {
    return getAwsEmulator(ContainerType.DYNAMODB);
  }

  public static AwsEmulatorContainer getEventBridge() {
    return getAwsEmulator(ContainerType.EVENTBRIDGE);
  }

  public static KafkaContainer getKafka() {
    return (KafkaContainer) get(ContainerType.KAFKA);
  }

  public static AwsEmulatorContainer getKinesis() {
    return getAwsEmulator(ContainerType.KINESIS);
  }

  public static AwsEmulatorContainer getKms() {
    return getAwsEmulator(ContainerType.KMS);
  }

  public static AwsEmulatorContainer getLambda() {
    return getAwsEmulator(ContainerType.LAMBDA);
  }

  public static MariaDBContainer getMariaDb() {
    return (MariaDBContainer) get(ContainerType.MARIADB);
  }

  public static MySQLContainer getMySql() {
    return (MySQLContainer) get(ContainerType.MYSQL);
  }

  public static AwsEmulatorContainer getParameterStore() {
    return getAwsEmulator(ContainerType.PARAMETER_STORE);
  }

  public static PostgreSQLContainer getPostgres() {
    return (PostgreSQLContainer) get(ContainerType.POSTGRES);
  }

  public static GenericContainer<?> getRedis() {
    return get(ContainerType.REDIS);
  }

  public static AwsEmulatorContainer getS3() {
    return getAwsEmulator(ContainerType.S3);
  }

  public static AwsEmulatorContainer getSecretsManager() {
    return getAwsEmulator(ContainerType.SECRETS_MANAGER);
  }

  public static AwsEmulatorContainer getSes() {
    return getAwsEmulator(ContainerType.SES);
  }

  public static AwsEmulatorContainer getSns() {
    return getAwsEmulator(ContainerType.SNS);
  }

  public static AwsEmulatorContainer getSqs() {
    return getAwsEmulator(ContainerType.SQS);
  }

  public static AwsEmulatorContainer getStepFunctions() {
    return getAwsEmulator(ContainerType.STEP_FUNCTIONS);
  }

  public static AwsEmulatorContainer getSts() {
    return getAwsEmulator(ContainerType.STS);
  }

  public static GenericContainer<?> getValkey() {
    return get(ContainerType.VALKEY);
  }

  public static WireMockContainer getWireMock() {
    return (WireMockContainer) get(ContainerType.WIREMOCK);
  }

  /**
   * Whether the test class or test method that runs now has enabled the container.
   */
  public static boolean isEnabled(ContainerType type) {
    Assert.notNull(type, "type must not be null");

    return RunningContainers.isEnabled(type);
  }
}
