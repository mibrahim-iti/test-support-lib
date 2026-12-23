package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.registry.AnnotationConfigRegistry;
import com.testing.containers.registry.ContainerRegistry;

/**
 * A test class of Spring without Spring Boot is a Spring test class as well: the listener of the library starts its containers once, its application
 * context knows them, and the stubs work on the class and on a method.
 */
@SpringJUnitConfig(SpringWithoutBootIntegrationTest.EmptyConfiguration.class)
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/spring-without-boot", status = 204)
class SpringWithoutBootIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldGiveTheApplicationContextTheAddressOfTheContainer() {
    assertEquals(ContainerRegistry.getWireMock().getBaseUrl(), environment.getProperty("wiremock.server.base-url"));
  }

  @Test
  @WireMockConfig(path = "/api/spring-without-boot", status = 503)
  void shouldLetAMethodOverrideThePathOfTheClass() {
    assertEquals(503, new TestHttpClient().getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/spring-without-boot"));
  }

  @Test
  void shouldStubThePathDeclaredOnTheClass() {
    assertEquals(204, new TestHttpClient().getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/spring-without-boot"));
    AnnotationConfigRegistry.verifyRequests();
  }

  @Configuration
  static class EmptyConfiguration {
  }
}
