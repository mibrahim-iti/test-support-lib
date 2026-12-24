package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.core.env.Environment;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;
import io.github.mibrahimiti.containers.registry.WireMockRequests;

/**
 * A slice test of Spring Boot is a Spring test class like one with {@code @SpringBootTest}: the listener of the library starts its containers once, its
 * application context knows them, and the stubs work on the class and on a method. {@code @JsonTest} stands for the slices here because it needs no
 * further dependency.
 */
@JsonTest
@EnableWireMock
@WireMockStub(path = "/api/slice", status = 204)
class SliceTestIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldGiveTheApplicationContextTheAddressOfTheContainer() {
    assertEquals(ContainerRegistry.getWireMock().getBaseUrl(), environment.getProperty("wiremock.server.base-url"));
  }

  @Test
  @WireMockStub(path = "/api/slice", status = 503)
  void shouldLetAMethodOverrideThePathOfTheClass() {
    assertEquals(503, new TestHttpClient().getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/slice"));
  }

  @Test
  void shouldStubThePathDeclaredOnTheClass() {
    assertEquals(204, new TestHttpClient().getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/slice"));
    WireMockRequests.verify();
  }
}
