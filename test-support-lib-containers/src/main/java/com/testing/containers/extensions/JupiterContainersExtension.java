package com.testing.containers.extensions;

import java.util.Set;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;
import org.junit.platform.commons.support.HierarchyTraversalMode;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.annotation.AnnotationUtils;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.services.DockerContainersManager;
import com.testing.containers.services.WireMockStubs;

public class JupiterContainersExtension implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {
  private boolean classLevelUsed = false;

  private static boolean hasMethodLevelContainers(Class<?> testClass) {
    return !AnnotationSupport.findAnnotatedMethods(testClass, EnableTestContainers.class, HierarchyTraversalMode.TOP_DOWN).isEmpty();
  }

  @Override
  public void afterAll(@NonNull ExtensionContext extensionContext) {
    if (classLevelUsed) {
      ContainerRegistry.cleanup();
    }
  }

  @Override
  public void afterEach(@NonNull ExtensionContext extensionContext) {
    // Only containers started for this method end here; class-level containers (plain JUnit or Spring) outlive single tests.
    if (!classLevelUsed && AnnotationUtils.findAnnotation(extensionContext.getRequiredTestMethod(), EnableTestContainers.class) != null) {
      ContainerRegistry.cleanup();
    } else if (!extensionContext.getRequiredTestClass().isAnnotationPresent(SpringBootTest.class)) {
      // On a Spring test class the listener takes care of the stubs of a method
      WireMockStubs.removeMethodStubs();
    }
  }

  @Override
  public void beforeAll(ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();
    // Composed annotations such as @EnablePostgresOnlyTest and inherited methods count as well, because the Spring listener also starts containers for them
    EnableTestContainers classAnnotations = AnnotationUtils.findAnnotation(testClass, EnableTestContainers.class);

    if (classAnnotations != null && hasMethodLevelContainers(testClass)) {
      throw new IllegalStateException(
          "@EnableTestContainers must be applied either on the class or methods, but not both in class: " + testClass.getName()
      );
    }

    if (classAnnotations != null && !testClass.isAnnotationPresent(SpringBootTest.class)) {
      classLevelUsed = true;
      Set<ContainerType> containerTypes = ContainerType.setOf(classAnnotations.value());
      DockerContainersManager.init(containerTypes);
      WireMockStubs.apply(testClass);
    }
  }

  @Override
  public void beforeEach(@NonNull ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();

    if (testClass.isAnnotationPresent(SpringBootTest.class) && hasMethodLevelContainers(testClass)) {
      throw new IllegalStateException(
          "It's not possible to use @EnableTestContainers annotation in the method level for a class annotated with @SpringBootTest");
    }

    EnableTestContainers methodAnnotations = AnnotationUtils.findAnnotation(extensionContext.getRequiredTestMethod(), EnableTestContainers.class);

    if (!classLevelUsed && methodAnnotations != null) {
      Set<ContainerType> containerTypes = ContainerType.setOf(methodAnnotations.value());
      DockerContainersManager.init(containerTypes);
      WireMockStubs.apply(extensionContext.getRequiredTestMethod());
    } else if (!testClass.isAnnotationPresent(SpringBootTest.class)) {
      // The containers of the class run already: a method can still declare stubs of its own, which last for that method
      WireMockStubs.applyMethodStubs(extensionContext.getRequiredTestMethod());
    }
  }
}
