package io.github.mibrahimiti.containers.internal.services;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.Assert;

import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.stubbing.StubMapping;

import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.model.HttpStatus;
import io.github.mibrahimiti.containers.internal.model.UrlPath;
import io.github.mibrahimiti.containers.internal.registry.WireMockStubRegistry;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Prepares the WireMock container for a test class or test method: it points the static WireMock client at the container and stubs the declared paths.
 */
public final class WireMockStubManager {
  private static final String WIREMOCK_NOT_ENABLED = "@WireMockStub needs the WIREMOCK container, which is not enabled for ";
  // The stubs of the test method that runs now, kept so that they can be removed when the method ends
  private static final List<StubMapping> methodMappings = new ArrayList<>();
  private static final List<WireMockStub> methodStubs = new ArrayList<>();

  private WireMockStubManager() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Stubs the paths declared on a test class or on a test method that starts its own containers. The stubs last as long as the WireMock container.
   *
   * @throws IllegalStateException when paths are declared and the WireMock container does not run, or when a path or a status is not valid
   */
  public static void apply(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, "testClassOrMethod must not be null");

    Set<WireMockStub> wireMockStubs = AnnotatedElementUtils.findMergedRepeatableAnnotations(testClassOrMethod, WireMockStub.class);

    if (!ContainerRegistry.isEnabled(ContainerType.WIREMOCK)) {
      if (!wireMockStubs.isEmpty()) {
        throw new IllegalStateException(WIREMOCK_NOT_ENABLED + testClassOrMethod);
      }
      return;
    }

    WireMockContainer wireMockContainer = ContainerRegistry.getWireMock();
    // With the static client pointed at the container, tests can add their own stubs through WireMock.stubFor(...)
    WireMock.configureFor(wireMockContainer.getHost(), wireMockContainer.getPort());

    // Every stub is checked before the first one is added
    List<MappingBuilder> mappings = mappingsOf(wireMockStubs, testClassOrMethod);
    WireMockStubRegistry.registerWireMockStub(wireMockStubs.toArray(new WireMockStub[0]));
    mappings.forEach(WireMock::stubFor);
  }

  /**
   * Stubs the paths declared on a test method whose WireMock container runs for the whole class. The stubs come on top of the ones of the class: for a path
   * that both declare, the method wins. They last until {@link #removeMethodStubs()}.
   *
   * @throws IllegalStateException when the method declares paths and the WireMock container does not run, or when a path or a status is not valid
   */
  public static void applyMethodStubs(Method testMethod) {
    Assert.notNull(testMethod, "testMethod must not be null");

    Set<WireMockStub> wireMockStubs = AnnotatedElementUtils.findMergedRepeatableAnnotations(testMethod, WireMockStub.class);
    if (wireMockStubs.isEmpty()) {
      return;
    }
    if (!ContainerRegistry.isEnabled(ContainerType.WIREMOCK)) {
      throw new IllegalStateException(WIREMOCK_NOT_ENABLED + testMethod);
    }

    List<MappingBuilder> mappings = mappingsOf(wireMockStubs, testMethod);
    WireMockStubRegistry.registerWireMockStub(wireMockStubs.toArray(new WireMockStub[0]));
    methodStubs.addAll(wireMockStubs);
    for (MappingBuilder mapping : mappings) {
      // WireMock answers with the stub that was added last, so this one goes before a stub of the class for the same path
      methodMappings.add(WireMock.stubFor(mapping));
    }
  }

  /**
   * Forgets the stubs of the test method without removing them from the container, for the case that the container stops anyway.
   */
  public static void forgetMethodStubs() {
    methodMappings.clear();
    methodStubs.clear();
  }

  /**
   * Removes the stubs that {@link #applyMethodStubs(Method)} added, so the next test method sees only the stubs of the class.
   */
  public static void removeMethodStubs() {
    try {
      for (StubMapping methodMapping : methodMappings) {
        WireMock.removeStub(methodMapping);
      }
    } finally {
      // Also when the container does not answer: the stubs must not be sent to the container of a later test
      WireMockStubRegistry.unregisterWireMockStub(methodStubs);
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

  private static MappingBuilder mappingOf(WireMockStub wireMockStub) {
    UrlPath path = new UrlPath(wireMockStub.path());
    HttpStatus status = new HttpStatus(wireMockStub.status());
    return WireMock.any(WireMock.urlEqualTo(path.value())).willReturn(WireMock.aResponse().withStatus(status.value()));
  }

  private static List<MappingBuilder> mappingsOf(Set<WireMockStub> wireMockStubs, AnnotatedElement testClassOrMethod) {
    try {
      return wireMockStubs.stream().map(WireMockStubManager::mappingOf).toList();
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("@WireMockStub on %s cannot be used. %s".formatted(testClassOrMethod, e.getMessage()), e);
    }
  }
}
