package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.EnumSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.registry.WireMockStubRegistry;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.KeepContainers;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;
import io.github.mibrahimiti.containers.listeners.ContainersTestExecutionListener;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * With {@code test-support-lib.keep-containers} set, a container outlives the test class that started it and serves the next class that asks for its type.
 * The setting has to be the same for the whole test run.
 */
class KeptContainersIntegrationTest {
  private static ExtensionContext contextFor(Class<?> testClass) {
    ExtensionContext extensionContext = mock(ExtensionContext.class);
    doReturn(testClass).when(extensionContext).getRequiredTestClass();
    return extensionContext;
  }

  @BeforeEach
  void keepContainers() {
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "true");
  }

  @Test
  void shouldEmptyTheWireMockContainerWhenAClassEnds() {
    JupiterContainersExtension extension = new JupiterContainersExtension();
    TestHttpClient client = new TestHttpClient();

    extension.beforeAll(contextFor(ClassWithStub.class));
    String stubbedUrl = ContainerRegistry.getWireMock().getBaseUrl() + "/api/first";
    assertEquals(200, client.getStatus(stubbedUrl));
    extension.afterAll(contextFor(ClassWithStub.class));

    extension.beforeAll(contextFor(ClassWithoutStub.class));
    assertEquals(404, client.getStatus(stubbedUrl));
    assertTrue(WireMockStubRegistry.getWireMockStubs().isEmpty());
  }

  @Test
  void shouldGoWithTheTestRunWhenAClassHasNoSetting() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    WireMockContainer container = ContainerRegistry.getWireMock();
    DockerContainersManager.endUse(KeepContainers.YES);

    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    DockerContainersManager.endUse(KeepContainers.NOT_SET);

    assertTrue(container.isRunning());
  }

  @Test
  void shouldHandTheKeptContainerToTheNextClass() {
    JupiterContainersExtension extension = new JupiterContainersExtension();

    extension.beforeAll(contextFor(ClassWithStub.class));
    WireMockContainer container = ContainerRegistry.getWireMock();
    String baseUrl = container.getBaseUrl();
    extension.afterAll(contextFor(ClassWithStub.class));

    assertTrue(container.isRunning());
    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
    assertNull(System.getProperty("wiremock.server.base-url"));

    extension.beforeAll(contextFor(ClassWithoutStub.class));
    assertSame(container, ContainerRegistry.getWireMock());
    assertEquals(baseUrl, System.getProperty("wiremock.server.base-url"));
  }

  @Test
  void shouldNotDiscardTheSpringContextWhenAClassEnds() {
    TestContext testContext = mock(TestContext.class);
    doReturn(ClassWithoutStub.class).when(testContext).getTestClass();
    ContainersTestExecutionListener listener = new ContainersTestExecutionListener();

    listener.beforeTestClass(testContext);
    WireMockContainer container = ContainerRegistry.getWireMock();
    listener.afterTestClass(testContext);

    verify(testContext, never()).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
    assertTrue(container.isRunning());
  }

  @Test
  void shouldReadTheSettingFromTheApplicationContextOfASpringTestClass() {
    System.clearProperty(LibrarySettings.KEEP_CONTAINERS);
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    doReturn(new MockEnvironment().withProperty(LibrarySettings.KEEP_CONTAINERS, "true")).when(applicationContext).getEnvironment();
    TestContext testContext = mock(TestContext.class);
    doReturn(ClassWithoutStub.class).when(testContext).getTestClass();
    doReturn(true).when(testContext).hasApplicationContext();
    doReturn(applicationContext).when(testContext).getApplicationContext();
    ContainersTestExecutionListener listener = new ContainersTestExecutionListener();

    listener.beforeTestClass(testContext);
    WireMockContainer container = ContainerRegistry.getWireMock();
    listener.afterTestClass(testContext);

    verify(testContext, never()).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
    assertTrue(container.isRunning());
  }

  @Test
  void shouldRejectAClassThatStopsContainersAfterAnEarlierClassKeptThem() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    DockerContainersManager.endUse(KeepContainers.YES);
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));

    WireMockContainer container = ContainerRegistry.getWireMock();

    assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.endUse(KeepContainers.NO));

    // The class is told about its setting, and it leaves nothing in use for the next class
    assertTrue(container.isRunning());
    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
    assertNull(System.getProperty("wiremock.server.base-url"));
  }

  @Test
  void shouldEndTheUseOfTheContainersWhenTheSettingOfTheApplicationCannotBeRead() {
    System.clearProperty(LibrarySettings.KEEP_CONTAINERS);
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    doReturn(new MockEnvironment().withProperty(LibrarySettings.KEEP_CONTAINERS, "yes")).when(applicationContext).getEnvironment();
    TestContext testContext = mock(TestContext.class);
    doReturn(ClassWithoutStub.class).when(testContext).getTestClass();
    doReturn(true).when(testContext).hasApplicationContext();
    doReturn(applicationContext).when(testContext).getApplicationContext();
    ContainersTestExecutionListener listener = new ContainersTestExecutionListener();
    listener.beforeTestClass(testContext);

    assertThrowsExactly(IllegalStateException.class, () -> listener.afterTestClass(testContext));

    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
  }

  @Test
  void shouldServeAnotherAwsServiceFromTheKeptEmulator() {
    DockerContainersManager.init(EnumSet.of(ContainerType.SQS));
    AwsEmulatorContainer emulator = ContainerRegistry.getSqs();
    DockerContainersManager.endUse(LibrarySettings.keepContainers());

    DockerContainersManager.init(EnumSet.of(ContainerType.S3));

    assertSame(emulator, ContainerRegistry.getS3());
    assertFalse(ContainerRegistry.isEnabled(ContainerType.SQS));
  }

  @Test
  void shouldStopKeptContainersWhenEverythingIsCleanedUp() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    WireMockContainer container = ContainerRegistry.getWireMock();
    DockerContainersManager.endUse(LibrarySettings.keepContainers());

    RunningContainers.stopAll();

    assertFalse(container.isRunning());
  }

  @Test
  void shouldStopTheContainersOfAClassWithoutSettingWhenNoneWereKept() {
    DockerContainersManager.init(EnumSet.of(ContainerType.WIREMOCK));
    WireMockContainer container = ContainerRegistry.getWireMock();

    DockerContainersManager.endUse(KeepContainers.NOT_SET);

    assertFalse(container.isRunning());
  }

  @AfterEach
  void stopContainers() {
    System.clearProperty(LibrarySettings.KEEP_CONTAINERS);
    RunningContainers.stopAll();
  }

  @EnableWireMock
  @WireMockStub(path = "/api/first")
  static class ClassWithStub {
  }

  @EnableWireMock
  static class ClassWithoutStub {
  }
}
