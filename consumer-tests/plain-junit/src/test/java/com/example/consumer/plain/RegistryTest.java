package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.exceptions.ContainerNotEnabledException;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The registry answers for the containers of the current test, and only for those.
 */
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.REDIS, ContainerType.S3, ContainerType.WIREMOCK})
class RegistryTest {
  @Test
  void shouldGiveTheAddressesOfTheContainers() {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();
    GenericContainer<?> redis = ContainerRegistry.getRedis();
    AwsEmulatorContainer aws = ContainerRegistry.getS3();
    WireMockContainer wireMock = ContainerRegistry.getWireMock();

    assertTrue(postgres.getJdbcUrl().startsWith("jdbc:postgresql://"), postgres.getJdbcUrl());
    assertTrue(redis.getMappedPort(6379) > 0);
    assertTrue(aws.getEndpoint().getPort() > 0);
    assertEquals("us-east-1", aws.getRegion());
    assertTrue(wireMock.getBaseUrl().endsWith(":" + wireMock.getPort()), wireMock.getBaseUrl());
  }

  @Test
  void shouldKnowOnlyTheContainersOfThisTest() {
    assertTrue(ContainerRegistry.isEnabled(ContainerType.POSTGRES));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.ARTEMIS));
    assertThrowsExactly(ContainerNotEnabledException.class, ContainerRegistry::getArtemis);
  }
}
