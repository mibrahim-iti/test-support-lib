package com.testing.containers.services;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.AnnotationUtils;
import org.wiremock.integrations.testcontainers.WireMockContainer;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.AnnotationConfigRegistry;
import com.testing.containers.registry.ContainerRegistry;

/**
 * Prepares the WireMock container for a test class or test method: it points the static WireMock client at the container and stubs the declared paths.
 */
public final class WireMockStubs {
  private WireMockStubs() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  public static void apply(Class<?> testClass) {
    apply(testClass, AnnotationUtils.findAnnotation(testClass, EnableTestContainers.class));
  }

  public static void apply(Method testMethod) {
    apply(testMethod, AnnotationUtils.findAnnotation(testMethod, EnableTestContainers.class));
  }

  private static void apply(AnnotatedElement testClassOrMethod, @Nullable EnableTestContainers enableTestContainers) {
    List<WireMockConfig> wireMockConfigs = new ArrayList<>();
    if (enableTestContainers != null) {
      wireMockConfigs.addAll(Arrays.asList(enableTestContainers.wireMockConfig()));
    }
    wireMockConfigs.addAll(AnnotatedElementUtils.findMergedRepeatableAnnotations(testClassOrMethod, WireMockConfig.class));

    if (!ContainerRegistry.isEnabled(ContainerType.WIREMOCK)) {
      if (!wireMockConfigs.isEmpty()) {
        throw new IllegalStateException("@WireMockConfig needs the WIREMOCK container, which is not enabled for " + testClassOrMethod);
      }
      return;
    }

    WireMockContainer wireMockContainer = ContainerRegistry.getWireMock();
    // With the static client pointed at the container, tests can add their own stubs through WireMock.stubFor(...)
    WireMock.configureFor(wireMockContainer.getHost(), wireMockContainer.getMappedPort(8080));

    AnnotationConfigRegistry.registerWireMockConfig(wireMockConfigs.toArray(new WireMockConfig[0]));
    for (WireMockConfig wireMockConfig : wireMockConfigs) {
      WireMock.stubFor(WireMock.any(WireMock.urlEqualTo(wireMockConfig.path())).willReturn(WireMock.aResponse().withStatus(wireMockConfig.status())));
    }
  }
}
