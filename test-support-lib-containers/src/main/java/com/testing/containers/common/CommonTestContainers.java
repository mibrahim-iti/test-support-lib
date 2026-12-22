package com.testing.containers.common;

import java.time.Duration;

import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.testing.containers.enums.ContainerImage;

public final class CommonTestContainers {
  private static final String SHARED_SERVICES_DOCKER_PUBLIC = ""; //CHANGE ME if you must use a private registery for your company, example: docker.io/

  private CommonTestContainers() {
  }

  @SuppressWarnings("resource")
  public static ArtemisContainer artemis() {
    return new ArtemisContainer(getDockerImageName(ContainerImage.ARTEMIS))
        .withEnv("ANONYMOUS_LOGIN", "true")
        .withStartupTimeout(Duration.ofMinutes(1));
  }

  @SuppressWarnings("resource")
  public static LocalStackContainer localStack(String... services) {
    return new LocalStackContainer(getDockerImageName(ContainerImage.LOCALSTACK))
        .withServices(services);
  }

  @SuppressWarnings("resource")
  public static PostgreSQLContainer postgres() {
    return new PostgreSQLContainer(getDockerImageName(ContainerImage.POSTGRES));
  }

  @SuppressWarnings({"resource", "rawtypes"})
  public static GenericContainer redis() {
    return new GenericContainer<>(getDockerImageName(ContainerImage.REDIS))
        .withExposedPorts(6379);
  }

  @SuppressWarnings({"resource", "rawtypes"})
  public static GenericContainer valkey() {
    return new GenericContainer<>(getDockerImageName(ContainerImage.VALKEY))
        .withExposedPorts(6379);
  }

  @SuppressWarnings("resource")
  public static WireMockContainer wiremock() {
    return new WireMockContainer(getDockerImageName(ContainerImage.WIREMOCK));
  }

  private static DockerImageName getDockerImageName(ContainerImage image) {
    String repository = image.getRepository();
    return DockerImageName.parse(SHARED_SERVICES_DOCKER_PUBLIC + repository).withTag(image.getTag()).asCompatibleSubstituteFor(repository);
  }
}
