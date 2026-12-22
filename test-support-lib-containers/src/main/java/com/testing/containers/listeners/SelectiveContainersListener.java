package com.testing.containers.listeners;

import java.util.Objects;

import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.services.DockerContainersManager;
import com.testing.containers.services.WireMockStubs;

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
    } else {
      WireMockStubs.removeMethodStubs();
    }
  }

  @Override
  public void beforeTestClass(TestContext testContext) {
    EnableTestContainers annotation = AnnotationUtils.findAnnotation(testContext.getTestClass(), EnableTestContainers.class);

    if (Objects.nonNull(annotation)) {
      DockerContainersManager.init(ContainerType.setOf(annotation.value()));
      WireMockStubs.apply(testContext.getTestClass());
    }
  }

  @Override
  public void beforeTestMethod(TestContext testContext) {
    EnableTestContainers annotation = AnnotationUtils.findAnnotation(testContext.getTestMethod(), EnableTestContainers.class);

    if (Objects.nonNull(annotation)) {
      DockerContainersManager.init(ContainerType.setOf(annotation.value()));
      WireMockStubs.apply(testContext.getTestMethod());
    } else {
      // The containers of the class run already: a method can still declare stubs of its own, which last for that method
      WireMockStubs.applyMethodStubs(testContext.getTestMethod());
    }
  }
}
