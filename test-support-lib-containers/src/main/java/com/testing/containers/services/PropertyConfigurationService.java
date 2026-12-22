package com.testing.containers.services;

import org.testcontainers.containers.ContainerState;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.testing.containers.common.AwsEmulatorContainer;
import com.testing.containers.enums.ContainerType;

final class PropertyConfigurationService {
  private PropertyConfigurationService() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  public static void configureArtemis(ContainerState container) {
    System.setProperty("spring.artemis.mode", "native");
    System.setProperty("spring.artemis.host", container.getHost());
    System.setProperty("spring.artemis.port", container.getMappedPort(61616).toString());
  }

  public static void configureAwsEmulator(AwsEmulatorContainer container) {
    System.setProperty("aws.accessKeyId", container.getAccessKey());
    System.setProperty("aws.secretKey", container.getSecretKey());
    System.setProperty("aws.region", container.getRegion());
  }

  /**
   * Points Spring Cloud AWS at the emulator for one AWS service.
   */
  public static void configureAwsService(ContainerType awsService, AwsEmulatorContainer container) {
    System.setProperty("spring.cloud.aws." + awsService.getName() + ".endpoint", container.getEndpoint().toString());
    if (awsService == ContainerType.S3) {
      // The address of the emulator has no room for the bucket name, so the bucket goes into the path
      System.setProperty("spring.cloud.aws.s3.path-style-access-enabled", "true");
    }
  }

  public static void configurePostgres(PostgreSQLContainer container) {
    System.setProperty("spring.datasource.url", container.getJdbcUrl());
    System.setProperty("spring.datasource.username", container.getUsername());
    System.setProperty("spring.datasource.password", container.getPassword());
  }

  public static void configureRedis(ContainerState container) {
    System.setProperty("spring.redis.host", container.getHost());
    System.setProperty("spring.redis.port", String.valueOf(container.getMappedPort(6379)));
  }

  public static void configureWireMock(ContainerState container) {
    System.setProperty("wiremock.server.port", String.valueOf(container.getMappedPort(8080)));
  }
}
