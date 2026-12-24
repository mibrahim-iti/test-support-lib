package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;
import io.github.mibrahimiti.containers.registry.WireMockRequests;

/**
 * {@link WireMockStub} works next to a shortcut annotation on a Spring test class, on the class and on single methods.
 */
@SpringBootTest
@EnableWireMock
@WireMockStub(path = "/api/spring", status = 204)
class WireMockStubSpringIntegrationTest {
  @Test
  @WireMockStub(path = "/api/spring", status = 503)
  void shouldLetAMethodOverrideThePathOfTheClass() {
    assertEquals(503, new TestHttpClient().getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/spring"));
  }

  @Test
  void shouldStubThePathDeclaredOnTheClass() {
    TestHttpClient client = new TestHttpClient();

    assertEquals(204, client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/spring"));
    WireMockRequests.verify();
  }
}
