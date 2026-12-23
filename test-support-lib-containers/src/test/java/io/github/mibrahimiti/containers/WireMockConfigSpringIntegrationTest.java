package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.registry.AnnotationConfigRegistry;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * {@link WireMockConfig} works next to a shortcut annotation on a Spring test class, on the class and on single methods.
 */
@SpringBootTest
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/spring", status = 204)
class WireMockConfigSpringIntegrationTest {
  @Test
  @WireMockConfig(path = "/api/spring", status = 503)
  void shouldLetAMethodOverrideThePathOfTheClass() {
    assertEquals(503, new TestHttpClient().getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/spring"));
  }

  @Test
  void shouldStubThePathDeclaredOnTheClass() {
    TestHttpClient client = new TestHttpClient();

    assertEquals(204, client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/spring"));
    AnnotationConfigRegistry.verifyRequests();
  }
}
