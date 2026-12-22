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
      "com.testing.containers.customizers.TestContainersPropertyBuilder",
      "com.testing.containers.registry.AnnotationConfigRegistry",
      "com.testing.containers.registry.ContainerRegistry",
      "com.testing.containers.registry.SystemPropertyRegistry",
      "com.testing.containers.services.ContainerProperties",
      "com.testing.containers.services.DockerContainersManager",
      "com.testing.containers.services.EnabledContainers",
      "com.testing.containers.services.KeptApplicationContexts",
      "com.testing.containers.services.LibrarySettings",
      "com.testing.containers.services.ParallelRunner",
      "com.testing.containers.services.WireMockStubs"
  })
  void shouldRefuseToBeInstantiated(String className) throws ReflectiveOperationException {
    Constructor<?> constructor = Class.forName(className).getDeclaredConstructor();
    constructor.setAccessible(true);

    InvocationTargetException exception = assertThrowsExactly(InvocationTargetException.class, () -> constructor.newInstance());

    assertInstanceOf(IllegalStateException.class, exception.getCause());
  }
}
