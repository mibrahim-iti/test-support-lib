package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineExecutionResults;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.Event;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.KeepContainers;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * A test class whose image does not exist fails with a message that names it, and the next test class runs as if nothing had happened. JUnit runs the test
 * classes of this file here, so what it does after a failure is the real thing.
 */
class ContainerDoesNotStartIntegrationTest {
  private static final String DATASOURCE_URL = "spring.datasource.url";
  private static final String MISSING_IMAGE = "postgres:0.0-does-not-exist";

  private static EngineExecutionResults run(Class<?> testClass) {
    return EngineTestKit.engine("junit-jupiter").selectors(selectClass(testClass)).execute();
  }

  @ParameterizedTest
  @ValueSource(classes = {JUnitClass.class, JUnitMethod.class, SpringClass.class, SpringClassWithOneInstance.class})
  void shouldFailWithTheNameOfTheImageAndLeaveNothingBehind(Class<?> testClass) {
    EngineExecutionResults results = run(testClass);

    String message = results.allEvents().failed().stream()
        .map(event -> event.getRequiredPayload(TestExecutionResult.class).getThrowable().orElseThrow().getMessage())
        .findFirst()
        .orElseThrow();
    assertTrue(message.startsWith("1 of 2 containers did not start:\n- POSTGRES with " + MISSING_IMAGE), message);
    assertTrue(message.endsWith("Check the name and the version of the image, and whether this computer can reach its registry"), message);
    assertEquals(0, results.testEvents().succeeded().count());

    assertEquals(Set.of(), RunningContainers.enabledTypes());
    assertEquals(Optional.empty(), RunningContainers.find(ContainerType.WIREMOCK));
    assertNull(System.getProperty(DATASOURCE_URL));

    run(NextClass.class).testEvents().assertStatistics(statistics -> statistics.started(1).succeeded(1));
  }

  @Test
  void shouldKeepAContainerOfAnEarlierClassWithoutUsingIt() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    GenericContainer<?> kept = ContainerRegistry.getWireMock();
    DockerContainersManager.endUse(KeepContainers.YES);

    assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.init(JUnitClass.class));

    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
    DockerContainersManager.init(NextClass.class);
    assertSame(kept, ContainerRegistry.getWireMock());
  }

  @Test
  void shouldLeaveTheContainersOfTheClassAroundANestedClassInUse() {
    DockerContainersManager.init(NextClass.class);
    GenericContainer<?> outer = ContainerRegistry.getWireMock();

    assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.init(JUnitClass.class));

    assertSame(outer, ContainerRegistry.getWireMock());
    assertTrue(outer.isRunning());
  }

  @AfterEach
  void stopContainers() {
    RunningContainers.stopAll();
  }

  @EnablePostgres(image = MISSING_IMAGE)
  @EnableWireMock
  static class JUnitClass {
    @Test
    void shouldNotRun() {
    }
  }

  static class JUnitMethod {
    @EnablePostgres(image = MISSING_IMAGE)
    @EnableWireMock
    @Test
    void shouldNotRun() {
    }
  }

  @EnableWireMock
  static class NextClass {
    @Test
    void shouldHaveItsContainer() {
      assertEquals(Set.of(ContainerType.WIREMOCK), RunningContainers.enabledTypes());
      assertTrue(ContainerRegistry.getWireMock().isRunning());
    }
  }

  @Configuration
  static class NoBeans {
  }

  @EnablePostgres(image = MISSING_IMAGE)
  @EnableWireMock
  @SpringJUnitConfig(NoBeans.class)
  static class SpringClass {
    @Test
    void shouldNotRun() {
    }
  }

  @EnablePostgres(image = MISSING_IMAGE)
  @EnableWireMock
  @SpringJUnitConfig(NoBeans.class)
  @TestInstance(TestInstance.Lifecycle.PER_CLASS)
  static class SpringClassWithOneInstance {
    @Test
    void shouldNotRun() {
    }
  }
}
