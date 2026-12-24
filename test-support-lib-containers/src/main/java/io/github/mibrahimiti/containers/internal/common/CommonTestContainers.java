package io.github.mibrahimiti.containers.internal.common;

import java.time.Duration;

import org.springframework.util.Assert;
import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.common.WireMockContainer;

/**
 * How each container is created. Which image it runs is decided by the caller.
 */
public final class CommonTestContainers {
  private CommonTestContainers() {
  }

  @SuppressWarnings("resource")
  public static ArtemisContainer artemis(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return new ArtemisContainer(image)
        .withEnv("ANONYMOUS_LOGIN", "true")
        .withStartupTimeout(Duration.ofMinutes(1));
  }

  @SuppressWarnings("resource")
  public static AwsEmulatorContainer awsEmulator(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return new AwsEmulatorContainer(image);
  }

  @SuppressWarnings("resource")
  public static KafkaContainer kafka(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    // Testcontainers prepares the other internal topics for a single broker. Without these two, a share group would wait for three brokers
    return new KafkaContainer(image)
        .withEnv("KAFKA_SHARE_COORDINATOR_STATE_TOPIC_MIN_ISR", "1")
        .withEnv("KAFKA_SHARE_COORDINATOR_STATE_TOPIC_REPLICATION_FACTOR", "1");
  }

  @SuppressWarnings("resource")
  public static MySQLContainer mysql(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return new MySQLContainer(image);
  }

  @SuppressWarnings("resource")
  public static PostgreSQLContainer postgres(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return new PostgreSQLContainer(image);
  }

  @SuppressWarnings({"resource", "rawtypes"})
  public static GenericContainer redis(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return new GenericContainer<>(image)
        .withExposedPorts(6379);
  }

  @SuppressWarnings({"resource", "rawtypes"})
  public static GenericContainer valkey(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return new GenericContainer<>(image)
        .withExposedPorts(6379);
  }

  @SuppressWarnings("resource")
  public static WireMockContainer wiremock(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return new WireMockContainer(image);
  }
}
