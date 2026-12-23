package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.internal.registry.WireMockConfigRegistry;
import com.testing.containers.registry.AnnotationConfigRegistry;
import com.testing.containers.registry.ContainerRegistry;

/**
 * {@link WireMockConfig} works next to a shortcut annotation on a plain JUnit class, on the class and on single methods, and the static WireMock client is
 * ready for further stubs.
 */
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/found")
@WireMockConfig(path = "/api/missing", status = 404)
class WireMockConfigClassLevelIntegrationTest {
  private final TestHttpClient client = new TestHttpClient();

  @Test
  void shouldAcceptFurtherStubsThroughTheWireMockClient() {
    WireMock.stubFor(WireMock.get("/api/created").willReturn(WireMock.aResponse().withStatus(201)));

    assertEquals(201, client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/created"));
  }

  @Test
  @WireMockConfig(path = "/api/found", status = 500)
  void shouldLetAMethodOverrideAPathOfTheClass() {
    assertEquals(500, client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/found"));
  }

  @Test
  void shouldNotSeeTheStubsOfAnotherMethod() {
    String baseUrl = ContainerRegistry.getWireMock().getBaseUrl();

    assertEquals(200, client.getStatus(baseUrl + "/api/found"));
    assertEquals(404, client.getStatus(baseUrl + "/api/only-in-one-method"));
    assertEquals(2, WireMockConfigRegistry.getWireMockConfigs().size());
  }

  @Test
  @WireMockConfig(path = "/api/only-in-one-method", status = 202)
  void shouldStubThePathDeclaredOnTheMethod() {
    assertEquals(202, client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/only-in-one-method"));
    assertEquals(3, WireMockConfigRegistry.getWireMockConfigs().size());
  }

  @Test
  void shouldStubThePathsDeclaredOnTheClass() {
    String baseUrl = ContainerRegistry.getWireMock().getBaseUrl();

    assertEquals(200, client.getStatus(baseUrl + "/api/found"));
    assertEquals(404, client.getStatus(baseUrl + "/api/missing"));
    AnnotationConfigRegistry.verifyRequests();
  }
}
