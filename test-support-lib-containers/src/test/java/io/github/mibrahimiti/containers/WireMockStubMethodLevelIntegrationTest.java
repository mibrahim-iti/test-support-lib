package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * {@link WireMockStub} on a test method stubs its path for that method only.
 */
class WireMockStubMethodLevelIntegrationTest {
  @Test
  @EnableWireMock
  @WireMockStub(path = "/api/accepted", status = 202)
  void shouldStubThePathDeclaredOnTheMethod() {
    TestHttpClient client = new TestHttpClient();

    assertEquals(202, client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/accepted"));
  }
}
