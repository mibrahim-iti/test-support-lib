package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestInstanceFactoryContext;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.KeepContainers;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;
import io.github.mibrahimiti.containers.listeners.ContainersTestExecutionListener;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * With kept containers, a test class that carries {@link FreshContainers} gets new containers, and the Spring contexts built with the old ones are discarded.
 */
class FreshContainersIntegrationTest {
  private static ExtensionContext extensionContextFor(Class<?> testClass) {
    ExtensionContext extensionContext = mock(ExtensionContext.class);
    doReturn(testClass).when(extensionContext).getRequiredTestClass();
    return extensionContext;
  }

  private static TestInstanceFactoryContext instanceOf(Class<?> testClass) {
    TestInstanceFactoryContext factoryContext = mock(TestInstanceFactoryContext.class);
    doReturn(testClass).when(factoryContext).getTestClass();
    return factoryContext;
  }

  private static ExtensionContext lifecycleOf(TestInstance.Lifecycle lifecycle) {
    ExtensionContext extensionContext = mock(ExtensionContext.class);
    doReturn(Optional.of(lifecycle)).when(extensionContext).getTestInstanceLifecycle();
    return extensionContext;
  }

  private static TestContext testContextFor(Class<?> testClass) {
    TestContext testContext = mock(TestContext.class);
    doReturn(testClass).when(testContext).getTestClass();
    return testContext;
  }

  @BeforeEach
  void keepContainers() {
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "true");
  }

  @Test
  void shouldDiscardOnlyTheSpringContextsBuiltWithAReplacedContainer() {
    TestContext classWithWireMock = testContextFor(WithWireMock.class);
    TestContext classWithoutContainers = testContextFor(WithoutContainers.class);
    ContainersTestExecutionListener listener = new ContainersTestExecutionListener();
    listener.beforeTestClass(classWithWireMock);
    listener.afterTestClass(classWithWireMock);
    listener.beforeTestClass(classWithoutContainers);
    listener.afterTestClass(classWithoutContainers);

    listener.beforeTestClass(testContextFor(FreshWithWireMock.class));

    verify(classWithWireMock).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
    verify(classWithoutContainers, never()).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
  }

  @Test
  void shouldLeaveAContainerAloneThatTheClassAroundANestedClassUses() {
    JupiterContainersExtension extension = new JupiterContainersExtension();
    extension.beforeAll(extensionContextFor(WithWireMock.class));
    WireMockContainer container = ContainerRegistry.getWireMock();

    extension.beforeAll(extensionContextFor(WithWireMock.NestedFresh.class));

    assertSame(container, ContainerRegistry.getWireMock());
    assertTrue(container.isRunning());
  }

  @Test
  void shouldLeaveTheStartToTheListenerWithOneInstancePerMethod() {
    new JupiterContainersExtension().preConstructTestInstance(instanceOf(FreshSpringClass.class), lifecycleOf(TestInstance.Lifecycle.PER_METHOD));

    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
  }

  @Test
  void shouldReplaceTheKeptContainerBeforeTheOnlyInstanceOfASpringTestClassIsCreated() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    WireMockContainer keptContainer = ContainerRegistry.getWireMock();
    DockerContainersManager.endUse(KeepContainers.YES);

    new JupiterContainersExtension().preConstructTestInstance(instanceOf(FreshSpringClass.class), lifecycleOf(TestInstance.Lifecycle.PER_CLASS));

    WireMockContainer freshContainer = ContainerRegistry.getWireMock();
    assertNotSame(keptContainer, freshContainer);
    assertFalse(keptContainer.isRunning());
    assertEquals(204, new TestHttpClient().getStatus("%s/api/startup".formatted(freshContainer.getBaseUrl())));

    new ContainersTestExecutionListener().beforeTestClass(testContextFor(FreshSpringClass.class));
    assertSame(freshContainer, ContainerRegistry.getWireMock());
  }

  @Test
  void shouldReplaceTheKeptContainerForAClassThatAsksForFreshOnes() {
    JupiterContainersExtension extension = new JupiterContainersExtension();
    extension.beforeAll(extensionContextFor(WithWireMock.class));
    WireMockContainer keptContainer = ContainerRegistry.getWireMock();
    extension.afterAll(extensionContextFor(WithWireMock.class));

    extension.beforeAll(extensionContextFor(FreshWithWireMock.class));

    assertNotSame(keptContainer, ContainerRegistry.getWireMock());
    assertFalse(keptContainer.isRunning());
    assertTrue(ContainerRegistry.getWireMock().isRunning());
  }

  @Test
  void shouldReplaceTheKeptEmulatorForEveryAwsServiceItServed() {
    DockerContainersManager.init(EnumSet.of(ContainerType.SQS, ContainerType.S3));
    AwsEmulatorContainer keptEmulator = ContainerRegistry.getSqs();
    DockerContainersManager.endUse(KeepContainers.YES);

    DockerContainersManager.init(EnumSet.of(ContainerType.S3), Map.of(), List.of(), true);

    assertNotSame(keptEmulator, ContainerRegistry.getS3());
    assertFalse(keptEmulator.isRunning());
    assertTrue(RunningContainers.findRunning(ContainerType.SQS).isEmpty());
  }

  @Test
  void shouldReplaceTheKeptEmulatorForAnAwsServiceThatNoClassHasUsedYet() {
    DockerContainersManager.init(EnumSet.of(ContainerType.SQS));
    AwsEmulatorContainer keptEmulator = ContainerRegistry.getSqs();
    DockerContainersManager.endUse(KeepContainers.YES);

    DockerContainersManager.init(EnumSet.of(ContainerType.S3), Map.of(), List.of(), true);

    assertNotSame(keptEmulator, ContainerRegistry.getS3());
    assertFalse(keptEmulator.isRunning());
  }

  @AfterEach
  void stopContainers() {
    System.clearProperty(LibrarySettings.KEEP_CONTAINERS);
    RunningContainers.stopAll();
  }

  @EnableWireMock
  static class WithWireMock {
    @Nested
    @EnableWireMock
    @FreshContainers
    class NestedFresh {
    }
  }

  @EnableWireMock
  @FreshContainers
  static class FreshWithWireMock {
  }

  @SpringJUnitConfig
  @EnableWireMock
  @FreshContainers
  @WireMockStub(path = "/api/startup", status = 204)
  static class FreshSpringClass {
  }

  @EnableTestContainers
  static class WithoutContainers {
  }
}
