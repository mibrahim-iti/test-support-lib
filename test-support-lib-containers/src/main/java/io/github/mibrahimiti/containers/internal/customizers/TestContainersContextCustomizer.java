package io.github.mibrahimiti.containers.internal.customizers;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.MergedContextConfiguration;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.model.ImageName;
import io.github.mibrahimiti.containers.internal.model.ProfileName;
import io.github.mibrahimiti.containers.internal.services.ApplicationAddresses;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Makes the container types and images of a test class part of the key Spring uses to cache application contexts, so test classes that ask for different
 * containers never share a context. It also starts the containers and registers their properties when the context is built.
 */
record TestContainersContextCustomizer(Set<ContainerType> containerTypes, Map<ContainerType, ImageName> images) implements ContextCustomizer {
  TestContainersContextCustomizer {
    Assert.notNull(containerTypes, "containerTypes must not be null");
    Assert.notNull(images, "images must not be null");

    containerTypes = Set.copyOf(containerTypes);
    images = Map.copyOf(images);
  }

  @Override
  public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
    Assert.notNull(context, "context must not be null");
    Assert.notNull(mergedConfig, "mergedConfig must not be null");

    List<ProfileName> profiles = Arrays.stream(mergedConfig.getActiveProfiles()).map(ProfileName::new).toList();
    DockerContainersManager.init(containerTypes, images, profiles, false);
    ConfigurableEnvironment environment = context.getEnvironment();
    DockerContainersManager.rejectOtherImagesOf(environment, containerTypes, images.keySet());

    Map<String, Object> properties = TestContainersPropertyBuilder.buildProperties(containerTypes, environment);
    environment.getPropertySources().addFirst(new MapPropertySource(TestContainersPropertyBuilder.PROPERTY_SOURCE_NAME, properties));
    // Later than here, because @DynamicPropertySource and @PropertySource can still lead a property to the container, and before any bean connects
    context.addBeanFactoryPostProcessor(beanFactory -> ApplicationAddresses.rejectOtherServers(environment, containerTypes));
  }
}
