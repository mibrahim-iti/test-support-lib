package io.github.mibrahimiti.containers.internal.common;

import java.time.Duration;

import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;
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
    return new ArtemisContainer(image)
        .withEnv("ANONYMOUS_LOGIN", "true")
        .withStartupTimeout(Duration.ofMinutes(1));
  }

  @SuppressWarnings("resource")
  public static AwsEmulatorContainer awsEmulator(DockerImageName image) {
    return new AwsEmulatorContainer(image);
  }

  @SuppressWarnings("resource")
  public static PostgreSQLContainer postgres(DockerImageName image) {
    return new PostgreSQLContainer(image);
  }

  @SuppressWarnings({"resource", "rawtypes"})
  public static GenericContainer redis(DockerImageName image) {
    return new GenericContainer<>(image)
        .withExposedPorts(6379);
  }

  @SuppressWarnings({"resource", "rawtypes"})
  public static GenericContainer valkey(DockerImageName image) {
    return new GenericContainer<>(image)
        .withExposedPorts(6379);
  }

  @SuppressWarnings("resource")
  public static WireMockContainer wiremock(DockerImageName image) {
    return new WireMockContainer(image);
  }
}
