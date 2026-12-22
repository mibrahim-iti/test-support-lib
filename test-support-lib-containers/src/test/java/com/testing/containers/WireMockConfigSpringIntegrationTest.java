package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.registry.AnnotationConfigRegistry;
import com.testing.containers.registry.ContainerRegistry;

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
