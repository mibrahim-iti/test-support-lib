package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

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
