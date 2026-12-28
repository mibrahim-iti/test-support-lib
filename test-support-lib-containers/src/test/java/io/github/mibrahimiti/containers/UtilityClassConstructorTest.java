package io.github.mibrahimiti.containers;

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
      "io.github.mibrahimiti.containers.internal.common.ContainerStarter",
      "io.github.mibrahimiti.containers.internal.common.HealthEndpoint",
      "io.github.mibrahimiti.containers.internal.common.MySqlGreeting",
      "io.github.mibrahimiti.containers.internal.common.ParallelRunner",
      "io.github.mibrahimiti.containers.internal.common.ServiceCheck",
      "io.github.mibrahimiti.containers.internal.customizers.TestContainersPropertyBuilder",
      "io.github.mibrahimiti.containers.internal.extensions.SpringTestClasses",
      "io.github.mibrahimiti.containers.internal.registry.RunningContainers",
      "io.github.mibrahimiti.containers.internal.registry.SystemPropertyRegistry",
      "io.github.mibrahimiti.containers.internal.registry.WireMockStubRegistry",
      "io.github.mibrahimiti.containers.internal.services.ActiveProfilesAnnotations",
      "io.github.mibrahimiti.containers.internal.services.ApplicationAddresses",
      "io.github.mibrahimiti.containers.internal.services.ApplicationFiles",
      "io.github.mibrahimiti.containers.internal.services.ContainerProperties",
      "io.github.mibrahimiti.containers.internal.services.ContainerStarts",
      "io.github.mibrahimiti.containers.internal.services.DatabaseDrivers",
      "io.github.mibrahimiti.containers.internal.services.DockerContainersManager",
      "io.github.mibrahimiti.containers.internal.services.EnabledContainers",
      "io.github.mibrahimiti.containers.internal.services.ImageSettings",
      "io.github.mibrahimiti.containers.internal.services.KeptApplicationContexts",
      "io.github.mibrahimiti.containers.internal.services.LibrarySettings",
      "io.github.mibrahimiti.containers.internal.services.WireMockStubManager",
      "io.github.mibrahimiti.containers.internal.services.YamlSettings",
      "io.github.mibrahimiti.containers.registry.ContainerRegistry",
      "io.github.mibrahimiti.containers.registry.WireMockRequests"
  })
  void shouldRefuseToBeInstantiated(String className) throws ReflectiveOperationException {
    Constructor<?> constructor = Class.forName(className).getDeclaredConstructor();
    constructor.setAccessible(true);

    InvocationTargetException exception = assertThrowsExactly(InvocationTargetException.class, constructor::newInstance);

    assertInstanceOf(IllegalStateException.class, exception.getCause());
  }
}
