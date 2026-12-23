package io.github.mibrahimiti.containers.internal.services;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.springframework.core.annotation.AnnotatedElementUtils;

import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.WireMockConfigRegistry;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Prepares the WireMock container for a test class or test method: it points the static WireMock client at the container and stubs the declared paths.
 */
public final class WireMockStubs {
  private static final String WIREMOCK_NOT_ENABLED = "@WireMockConfig needs the WIREMOCK container, which is not enabled for ";
  // The stubs of the test method that runs now, kept so that they can be removed when the method ends
  private static final List<WireMockConfig> methodConfigs = new ArrayList<>();
  private static final List<StubMapping> methodStubs = new ArrayList<>();

  private WireMockStubs() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Stubs the paths declared on a test class or on a test method that starts its own containers. The stubs last as long as the WireMock container.
   *
   * @throws IllegalStateException when paths are declared and the WireMock container does not run
   */
  public static void apply(AnnotatedElement testClassOrMethod) {
    List<WireMockConfig> wireMockConfigs = new ArrayList<>(EnabledContainers.wireMockConfigsOf(testClassOrMethod));
    wireMockConfigs.addAll(AnnotatedElementUtils.findMergedRepeatableAnnotations(testClassOrMethod, WireMockConfig.class));

    if (!ContainerRegistry.isEnabled(ContainerType.WIREMOCK)) {
      if (!wireMockConfigs.isEmpty()) {
        throw new IllegalStateException(WIREMOCK_NOT_ENABLED + testClassOrMethod);
      }
      return;
    }

    WireMockContainer wireMockContainer = ContainerRegistry.getWireMock();
    // With the static client pointed at the container, tests can add their own stubs through WireMock.stubFor(...)
    WireMock.configureFor(wireMockContainer.getHost(), wireMockContainer.getPort());

    WireMockConfigRegistry.registerWireMockConfig(wireMockConfigs.toArray(new WireMockConfig[0]));
    for (WireMockConfig wireMockConfig : wireMockConfigs) {
      WireMock.stubFor(stubOf(wireMockConfig));
    }
  }

  /**
   * Stubs the paths declared on a test method whose WireMock container runs for the whole class. The stubs come on top of the ones of the class: for a path
   * that both declare, the method wins. They last until {@link #removeMethodStubs()}.
   *
   * @throws IllegalStateException when the method declares paths and the WireMock container does not run
   */
  public static void applyMethodStubs(Method testMethod) {
    List<WireMockConfig> wireMockConfigs = new ArrayList<>(AnnotatedElementUtils.findMergedRepeatableAnnotations(testMethod, WireMockConfig.class));
    if (wireMockConfigs.isEmpty()) {
      return;
    }
    if (!ContainerRegistry.isEnabled(ContainerType.WIREMOCK)) {
      throw new IllegalStateException(WIREMOCK_NOT_ENABLED + testMethod);
    }

    WireMockConfigRegistry.registerWireMockConfig(wireMockConfigs.toArray(new WireMockConfig[0]));
    methodConfigs.addAll(wireMockConfigs);
    for (WireMockConfig wireMockConfig : wireMockConfigs) {
      // WireMock answers with the stub that was added last, so this one goes before a stub of the class for the same path
      methodStubs.add(WireMock.stubFor(stubOf(wireMockConfig)));
    }
  }

  /**
   * Forgets the stubs of the test method without removing them from the container, for the case that the container stops anyway.
   */
  public static void forgetMethodStubs() {
    methodStubs.clear();
    methodConfigs.clear();
  }

  /**
   * Removes the stubs that {@link #applyMethodStubs(Method)} added, so the next test method sees only the stubs of the class.
   */
  public static void removeMethodStubs() {
    try {
      for (StubMapping methodStub : methodStubs) {
        WireMock.removeStub(methodStub);
      }
    } finally {
      // Also when the container does not answer: the stubs must not be sent to the container of a later test
      WireMockConfigRegistry.unregisterWireMockConfig(methodConfigs);
      forgetMethodStubs();
    }
  }

  /**
   * Removes every stub and every recorded request from the WireMock container, so a test class that gets this container next finds it empty.
   */
  public static void reset() {
    forgetMethodStubs();

    if (ContainerRegistry.isEnabled(ContainerType.WIREMOCK)) {
      WireMockContainer wireMockContainer = ContainerRegistry.getWireMock();
      WireMock.configureFor(wireMockContainer.getHost(), wireMockContainer.getPort());
      WireMock.reset();
    }
  }

  private static MappingBuilder stubOf(WireMockConfig wireMockConfig) {
    return WireMock.any(WireMock.urlEqualTo(wireMockConfig.path())).willReturn(WireMock.aResponse().withStatus(wireMockConfig.status()));
  }
}
