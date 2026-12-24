package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * With every container the service uses, the whole application context starts with all of its beans, as it does in production.
 */
@SpringBootTest(properties = "spring.main.lazy-initialization=false")
@EnableTestContainers({ContainerType.ARTEMIS, ContainerType.DYNAMODB, ContainerType.KAFKA, ContainerType.PARAMETER_STORE, ContainerType.POSTGRES,
    ContainerType.REDIS, ContainerType.S3, ContainerType.SECRETS_MANAGER, ContainerType.SNS, ContainerType.SQS, ContainerType.WIREMOCK})
class AllContainersIntegrationTest {
  @Test
  void shouldStartTheWholeApplication() {
    for (ContainerType containerType : new ContainerType[] {ContainerType.ARTEMIS, ContainerType.KAFKA, ContainerType.POSTGRES, ContainerType.REDIS,
        ContainerType.SQS, ContainerType.WIREMOCK}) {
      assertTrue(ContainerRegistry.get(containerType).isRunning(), containerType + " does not run");
    }
  }
}
