package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * A team can put the annotation of Spring and the ones of the library into an annotation of its own. A test class that carries only that annotation gets the
 * containers, and its application context knows them.
 */
@TeamAnnotationIntegrationTest.IntegrationTestOfTheTeam
class TeamAnnotationIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldGiveTheApplicationContextTheAddressOfTheContainer() {
    assertEquals(ContainerRegistry.getWireMock().getBaseUrl(), environment.getProperty("wiremock.server.base-url"));
  }

  @Test
  void shouldStartTheContainerOfTheAnnotation() {
    assertTrue(ContainerRegistry.getWireMock().isRunning());
  }

  @Retention(RetentionPolicy.RUNTIME)
  @Target(ElementType.TYPE)
  @SpringBootTest
  @EnableWireMockOnlyTest
  @interface IntegrationTestOfTheTeam {
  }
}
