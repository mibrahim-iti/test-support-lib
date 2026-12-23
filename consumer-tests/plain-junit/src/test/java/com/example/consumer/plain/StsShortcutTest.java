package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableStsOnlyTest;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;
import software.amazon.awssdk.services.sts.StsClient;

/**
 * STS has no support in Spring Cloud AWS, so with and without Spring an application builds the client itself. The library gives it the endpoint, as a
 * property and from the registry, and the credentials and the region through the system properties the AWS SDK reads.
 */
@EnableStsOnlyTest
class StsShortcutTest {
  @Test
  void shouldAnnounceTheEndpointAsAProperty() {
    assertEquals(ContainerRegistry.getSts().getEndpoint().toString(), System.getProperty("sts.endpoint"));
  }

  @Test
  void shouldKnowTheCaller() {
    try (StsClient sts = StsClient.builder().endpointOverride(ContainerRegistry.getSts().getEndpoint()).build()) {
      assertTrue(sts.getCallerIdentity().account().matches("\\d{12}"));
    }
  }
}
