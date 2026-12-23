package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * A test class without the annotations gets no containers, and no addresses of containers that other test classes have used.
 */
@SpringBootTest
class NoContainersIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldSeeNoContainerAndNoContainerProperty() {
    for (ContainerType containerType : ContainerType.values()) {
      assertFalse(ContainerRegistry.isEnabled(containerType), containerType + " is enabled");
    }
    assertNull(environment.getProperty("spring.datasource.url"));
    assertNull(environment.getProperty("spring.cloud.aws.sqs.endpoint"));
    assertNull(environment.getProperty("wiremock.server.base-url"));
  }
}
