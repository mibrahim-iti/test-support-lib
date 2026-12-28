package io.github.mibrahimiti.containers.internal.customizers;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.internal.services.EnabledContainers;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Registered in META-INF/spring.factories. Creates a customizer for every test class that carries {@link EnableTestContainers}, directly or through a composed
 * annotation. A {@code @Nested} class counts with the containers of the classes around it, so it shares their application context when it adds none.
 */
public final class TestContainersContextCustomizerFactory implements ContextCustomizerFactory {
  @Override
  public @Nullable ContextCustomizer createContextCustomizer(Class<?> testClass, List<ContextConfigurationAttributes> configAttributes) {
    Assert.notNull(testClass, "testClass must not be null");
    Assert.notNull(configAttributes, "configAttributes must not be null");

    if (!EnabledContainers.isPresent(testClass) && !EnabledContainers.isPresentOnEnclosingClass(testClass)) {
      return null;
    }

    return new TestContainersContextCustomizer(
        EnabledContainers.typesOfClassAndEnclosingClasses(testClass), EnabledContainers.imagesOfClassAndEnclosingClasses(testClass));
  }
}
