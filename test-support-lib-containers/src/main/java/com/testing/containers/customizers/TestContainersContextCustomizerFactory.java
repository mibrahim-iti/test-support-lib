package com.testing.containers.customizers;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;

/**
 * Registered in META-INF/spring.factories. Creates a customizer for every test class that carries {@link EnableTestContainers}, directly or through a composed
 * annotation.
 */
public final class TestContainersContextCustomizerFactory implements ContextCustomizerFactory {
  @Override
  public @Nullable ContextCustomizer createContextCustomizer(Class<?> testClass, List<ContextConfigurationAttributes> configAttributes) {
    EnableTestContainers annotation = AnnotationUtils.findAnnotation(testClass, EnableTestContainers.class);

    if (annotation == null) {
      return null;
    }

    return new TestContainersContextCustomizer(ContainerType.setOf(annotation.value()));
  }
}
