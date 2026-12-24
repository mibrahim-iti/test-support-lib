package io.github.mibrahimiti.containers.internal.customizers;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.MergedContextConfiguration;
import org.springframework.util.Assert;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.model.ImageName;
import io.github.mibrahimiti.containers.internal.model.ProfileName;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;

/**
 * Makes the container types and images of a test class part of the key Spring uses to cache application contexts, so test classes that ask for different
 * containers never share a context. It also starts the containers and registers their properties when the context is built.
 */
public final class TestContainersContextCustomizer implements ContextCustomizer {
  private final Set<ContainerType> containerTypes;
  private final Map<ContainerType, ImageName> images;

  TestContainersContextCustomizer(Set<ContainerType> containerTypes, Map<ContainerType, ImageName> images) {
    Assert.notNull(containerTypes, "containerTypes must not be null");
    Assert.notNull(images, "images must not be null");

    this.containerTypes = Set.copyOf(containerTypes);
    this.images = Map.copyOf(images);
  }

  @Override
  public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
    Assert.notNull(context, "context must not be null");
    Assert.notNull(mergedConfig, "mergedConfig must not be null");

    List<ProfileName> profiles = Arrays.stream(mergedConfig.getActiveProfiles()).map(ProfileName::new).toList();
    DockerContainersManager.init(containerTypes, images, profiles, false);
    DockerContainersManager.rejectOtherImagesOf(context.getEnvironment(), containerTypes, images.keySet());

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

    return containerTypes.equals(other.containerTypes) && images.equals(other.images);
  }

  @Override
  public int hashCode() {
    return Objects.hash(containerTypes, images);
  }
}
