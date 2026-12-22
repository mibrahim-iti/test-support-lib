package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.EnumSet;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.annotations.FreshContainers;
import com.testing.containers.common.AwsEmulatorContainer;
import com.testing.containers.common.WireMockContainer;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.extensions.JupiterContainersExtension;
import com.testing.containers.listeners.SelectiveContainersListener;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.services.DockerContainersManager;
import com.testing.containers.services.LibrarySettings;

/**
 * With kept containers, a test class that carries {@link FreshContainers} gets new containers, and the Spring contexts built with the old ones are discarded.
 */
class FreshContainersIntegrationTest {
  private static ExtensionContext extensionContextFor(Class<?> testClass) {
    ExtensionContext extensionContext = mock(ExtensionContext.class);
    doReturn(testClass).when(extensionContext).getRequiredTestClass();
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
    SelectiveContainersListener listener = new SelectiveContainersListener();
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
    DockerContainersManager.release(Optional.of(true));

    DockerContainersManager.init(EnumSet.of(ContainerType.S3), true);

    assertNotSame(keptEmulator, ContainerRegistry.getS3());
    assertFalse(keptEmulator.isRunning());
    assertTrue(ContainerRegistry.findRunning(ContainerType.SQS).isEmpty());
  }

  @Test
  void shouldReplaceTheKeptEmulatorForAnAwsServiceThatNoClassHasUsedYet() {
    DockerContainersManager.init(EnumSet.of(ContainerType.SQS));
    AwsEmulatorContainer keptEmulator = ContainerRegistry.getSqs();
    DockerContainersManager.release(Optional.of(true));

    DockerContainersManager.init(EnumSet.of(ContainerType.S3), true);

    assertNotSame(keptEmulator, ContainerRegistry.getS3());
    assertFalse(keptEmulator.isRunning());
  }

  @AfterEach
  void stopContainers() {
    System.clearProperty(LibrarySettings.KEEP_CONTAINERS);
    ContainerRegistry.cleanup();
  }

  @EnableWireMockOnlyTest
  static class WithWireMock {
    @Nested
    @EnableWireMockOnlyTest
    @FreshContainers
    class NestedFresh {
    }
  }

  @EnableWireMockOnlyTest
  @FreshContainers
  static class FreshWithWireMock {
  }

  @EnableTestContainers
  static class WithoutContainers {
  }
}
