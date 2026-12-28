package io.github.mibrahimiti.containers.internal.common;

import java.time.Duration;

import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mariadb.MariaDBContainer;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * How each container is created. Which image it runs is decided by the caller.
 */
public final class CommonTestContainers {
  // Artemis left ActiveMQ with version 2.50, and its image got a new name. Testcontainers knows only the old one before 2.0.5, which a project can still have
  private static final String ARTEMIS_IMAGE_OF_TESTCONTAINERS = "apache/activemq-artemis";
  private static final String IMAGE_REQUIRED = "image must not be null";
  // Testcontainers copies this script into the container after the start. Its own command runs the script as soon as the file is there, and fails for good with
  // "Text file busy", exit code 126, when Docker is still writing. This one tries again
  private static final String KAFKA_START = """
      script=/tmp/testcontainers_start.sh
      while [ ! -f $script ]; do sleep 0.1; done
      $script
      while [ $? -eq 126 ]; do sleep 0.1; $script; done
      """;

  private CommonTestContainers() {
  }

  @SuppressWarnings("resource")
  public static ArtemisContainer artemis(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    return new ArtemisContainer(image.asCompatibleSubstituteFor(ARTEMIS_IMAGE_OF_TESTCONTAINERS))
        .withEnv("ANONYMOUS_LOGIN", "true")
        // "Server is now active". Testcontainers waits for the web console, which starts after the broker has opened its ports
        .waitingFor(Wait.forLogMessage(".*AMQ221007.*", 1).withStartupTimeout(Duration.ofMinutes(1)));
  }

  public static AwsEmulatorContainer awsEmulator(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    return new AwsEmulatorContainer(image);
  }

  @SuppressWarnings("resource")
  public static KafkaContainer kafka(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    // Testcontainers prepares the other internal topics for a single broker. Without these two, a share group would wait for three brokers
    return new KafkaContainer(image)
        .withCommand("sh", "-c", KAFKA_START)
        .withEnv("KAFKA_SHARE_COORDINATOR_STATE_TOPIC_MIN_ISR", "1")
        .withEnv("KAFKA_SHARE_COORDINATOR_STATE_TOPIC_REPLICATION_FACTOR", "1");
  }

  @SuppressWarnings("resource")
  public static MariaDBContainer mariadb(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    // From version 4 on, the driver wants an encrypted connection unless the address says otherwise, and MariaDB 10.11 has no certificate for that
    return new GreetedMariaDbContainer(image).withUrlParam("sslMode", "disable");
  }

  public static MySQLContainer mysql(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    return new GreetedMySqlContainer(image);
  }

  public static PostgreSQLContainer postgres(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    return new PostgreSQLContainer(image);
  }

  @SuppressWarnings("resource")
  public static GenericContainer<?> redis(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    // Without this, Testcontainers runs a shell in the container to see whether the port is open, which takes longer than the start of Redis
    return new GenericContainer<>(image)
        .withExposedPorts(6379)
        .waitingFor(Wait.forLogMessage(".*Ready to accept connections.*", 1));
  }

  /**
   * Valkey is a fork of Redis: it speaks the same protocol on the same port.
   */
  public static GenericContainer<?> valkey(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    return redis(image);
  }

  @SuppressWarnings("resource")
  public static WireMockContainer wiremock(DockerImageName image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    // WireMock answers a few requests and ends, so its JVM is set up for a quick start and not for a long life
    return new WireMockContainer(image)
        .withEnv("JAVA_OPTS", "-XX:TieredStopAtLevel=1 -XX:+UseSerialGC");
  }
}
