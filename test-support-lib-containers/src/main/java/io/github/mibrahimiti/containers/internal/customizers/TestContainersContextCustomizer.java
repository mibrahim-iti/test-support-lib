package io.github.mibrahimiti.containers.internal.customizers;

import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.MergedContextConfiguration;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;

/**
 * Makes the container types of a test class part of the key Spring uses to cache application contexts, so test classes that ask for different containers never
 * share a context. It also starts the containers and registers their properties when the context is built.
 */
public final class TestContainersContextCustomizer implements ContextCustomizer {
  private final Set<ContainerType> containerTypes;

  TestContainersContextCustomizer(Set<ContainerType> containerTypes) {
    this.containerTypes = Set.copyOf(containerTypes);
  }

  @Override
  public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
    DockerContainersManager.init(containerTypes);

    context.getEnvironment()
        .getPropertySources()
        .addFirst(new MapPropertySource(TestContainersPropertyBuilder.PROPERTY_SOURCE_NAME, TestContainersPropertyBuilder.buildProperties(containerTypes)));
  }

  @Override
  public boolean equals(@Nullable Object object) {
    if (this == object) {
      return true;
    }
    if (!(object instanceof TestContainersContextCustomizer other)) {
      return false;
    }

    return containerTypes.equals(other.containerTypes);
  }

  @Override
  public int hashCode() {
    return containerTypes.hashCode();
  }
}
