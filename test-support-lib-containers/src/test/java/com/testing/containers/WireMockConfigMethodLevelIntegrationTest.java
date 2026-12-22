package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.registry.ContainerRegistry;

/**
 * {@link WireMockConfig} on a test method stubs its path for that method only.
 */
class WireMockConfigMethodLevelIntegrationTest {
  @Test
  @EnableWireMockOnlyTest
  @WireMockConfig(path = "/api/accepted", status = 202)
  void shouldStubThePathDeclaredOnTheMethod() {
    TestHttpClient client = new TestHttpClient();

    assertEquals(202, client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/accepted"));
  }
}
