package io.github.mibrahimiti.containers.internal.customizers;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.core.env.Environment;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.ContainerProperties;
import io.github.mibrahimiti.containers.internal.support.Assert;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Builds the Spring properties that point an application context at its containers.
 */
public final class TestContainersPropertyBuilder {
  public static final String PROPERTY_SOURCE_NAME = "testcontainers";

  private TestContainersPropertyBuilder() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * @param containerTypes the types the application context is built for. Other containers can be enabled at the same moment, for example the one a
   *                       {@code @Nested} class has added; a context must not learn their addresses, because nothing ties it to them
   * @param environment    the configuration of the application
   */
  public static Map<String, Object> buildProperties(Set<ContainerType> containerTypes, Environment environment) {
    Assert.notNull(containerTypes, "containerTypes must not be null");
    Assert.notNull(environment, "environment must not be null");

    Map<String, Object> properties = new HashMap<>();
    for (ContainerType containerType : containerTypes) {
      if (ContainerRegistry.isEnabled(containerType)) {
        properties.putAll(ContainerProperties.of(containerType, environment));
      }
    }
    return properties;
  }
}
