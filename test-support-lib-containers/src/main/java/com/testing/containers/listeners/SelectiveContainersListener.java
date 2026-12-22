package com.testing.containers.listeners;

import java.util.Objects;

import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;
import org.wiremock.integrations.testcontainers.WireMockContainer;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.AnnotationConfigRegistry;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.services.DockerContainersManager;

public class SelectiveContainersListener implements TestExecutionListener {
  @Override
  public void afterTestClass(TestContext testContext) {
    // The context holds the addresses of containers that stop here, so it must not be reused from the context cache
    if (Objects.nonNull(AnnotationUtils.findAnnotation(testContext.getTestClass(), EnableTestContainers.class))) {
      testContext.markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
    }

    ContainerRegistry.cleanup();
  }

  @Override
  public void afterTestMethod(TestContext testContext) {
    // Containers declared on the class live until afterTestClass; only method-level containers end with their method.
    if (Objects.nonNull(AnnotationUtils.findAnnotation(testContext.getTestMethod(), EnableTestContainers.class))) {
      ContainerRegistry.cleanup();
    }
  }

  @Override
  public void beforeTestClass(TestContext testContext) {
    EnableTestContainers annotation = AnnotationUtils.findAnnotation(testContext.getTestClass(), EnableTestContainers.class);

    if (Objects.nonNull(annotation)) {
      DockerContainersManager.init(ContainerType.setOf(annotation.value()));

      if (ContainerRegistry.isEnabled(ContainerType.WIREMOCK)) {
        AnnotationConfigRegistry.registerWireMockConfig(annotation.wireMockConfig());
        stubApis(annotation.wireMockConfig());
      }
    }
  }

  @Override
  public void beforeTestMethod(TestContext testContext) {
    EnableTestContainers annotation = AnnotationUtils.findAnnotation(testContext.getTestMethod(), EnableTestContainers.class);

    if (Objects.nonNull(annotation)) {
      DockerContainersManager.init(ContainerType.setOf(annotation.value()));
    }
  }

  private void stubApis(WireMockConfig... wireMockConfigs) {
    WireMockContainer wireMockContainer = ContainerRegistry.getWireMock();
    WireMock.configureFor(wireMockContainer.getHost(), wireMockContainer.getMappedPort(8080));

    for (WireMockConfig wireMockConfig : wireMockConfigs) {
      WireMock.stubFor(WireMock.any(WireMock.urlEqualTo(wireMockConfig.path()))
          .willReturn(WireMock.aResponse().withStatus(wireMockConfig.status())));
    }
  }
}
