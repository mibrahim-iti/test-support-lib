package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The static helper classes must not be instantiated, not even through reflection.
 */
class UtilityClassConstructorTest {
  @ParameterizedTest
  @ValueSource(strings = {
      "com.testing.containers.internal.customizers.TestContainersPropertyBuilder",
      "com.testing.containers.internal.extensions.SpringTestClasses",
      "com.testing.containers.internal.registry.RunningContainers",
      "com.testing.containers.internal.registry.SystemPropertyRegistry",
      "com.testing.containers.internal.registry.WireMockConfigRegistry",
      "com.testing.containers.internal.services.ContainerProperties",
      "com.testing.containers.internal.services.DockerContainersManager",
      "com.testing.containers.internal.services.EnabledContainers",
      "com.testing.containers.internal.services.KeptApplicationContexts",
      "com.testing.containers.internal.services.LibrarySettings",
      "com.testing.containers.internal.services.ParallelRunner",
      "com.testing.containers.internal.services.WireMockStubs",
      "com.testing.containers.internal.services.YamlSettings",
      "com.testing.containers.registry.AnnotationConfigRegistry",
      "com.testing.containers.registry.ContainerRegistry"
  })
  void shouldRefuseToBeInstantiated(String className) throws ReflectiveOperationException {
    Constructor<?> constructor = Class.forName(className).getDeclaredConstructor();
    constructor.setAccessible(true);

    InvocationTargetException exception = assertThrowsExactly(InvocationTargetException.class, () -> constructor.newInstance());

    assertInstanceOf(IllegalStateException.class, exception.getCause());
  }
}
