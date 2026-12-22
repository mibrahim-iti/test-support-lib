package com.testing.containers.customizers;

import java.util.HashMap;
import java.util.Map;

import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.services.ContainerProperties;

/**
 * Builds the Spring properties that point an application context at the containers that are currently enabled.
 */
public final class TestContainersPropertyBuilder {
  public static final String PROPERTY_SOURCE_NAME = "testcontainers";

  private TestContainersPropertyBuilder() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  public static Map<String, Object> buildProperties() {
    Map<String, Object> properties = new HashMap<>();
    for (ContainerType containerType : ContainerType.values()) {
      if (ContainerRegistry.isEnabled(containerType)) {
        properties.putAll(ContainerProperties.of(containerType));
      }
    }
    return properties;
  }
}
