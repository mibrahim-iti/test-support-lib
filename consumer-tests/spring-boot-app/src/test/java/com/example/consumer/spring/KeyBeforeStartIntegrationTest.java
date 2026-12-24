package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import io.github.mibrahimiti.containers.annotations.aws.EnableKms;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;
import software.amazon.awssdk.services.kms.KmsClient;

/**
 * The application needs a key that exists when it starts. The containers run before Spring asks for the dynamic properties, and the application context is
 * built after that, so this is the place to create the key.
 */
@SpringBootTest
@EnableKms
class KeyBeforeStartIntegrationTest {
  @Value("${orders.key-id}")
  private String keyId;
  @Value("${kms.endpoint}")
  private URI kmsEndpoint;

  @DynamicPropertySource
  static void createKey(DynamicPropertyRegistry registry) {
    try (KmsClient kms = KmsClient.builder().endpointOverride(ContainerRegistry.getKms().getEndpoint()).build()) {
      String keyId = kms.createKey().keyMetadata().keyId();
      kms.createAlias(request -> request.aliasName("alias/orders").targetKeyId(keyId));
      registry.add("orders.key-id", () -> keyId);
    }
  }

  @Test
  void applicationShouldFindItsKey() {
    try (KmsClient kms = KmsClient.builder().endpointOverride(kmsEndpoint).build()) {
      assertEquals(keyId, kms.describeKey(request -> request.keyId("alias/orders")).keyMetadata().keyId());
    }
  }
}
