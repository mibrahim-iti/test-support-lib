package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

class DockerContainersManagerTest {
  @Test
  void shouldNotTreatAnotherContainerAsAnAwsService() {
    assertThrowsExactly(IllegalArgumentException.class, () -> ContainerRegistry.getAwsEmulator(ContainerType.POSTGRES));
  }

  @Test
  void shouldRefuseToStartWithASettingThatCannotBeRead() {
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "maybe");
    try {
      assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.init(EnumSet.of(ContainerType.POSTGRES)));
    } finally {
      System.clearProperty(LibrarySettings.KEEP_CONTAINERS);
    }

    assertFalse(ContainerRegistry.isEnabled(ContainerType.POSTGRES));
  }

  @Test
  void shouldRegisterShutdownHook() throws ReflectiveOperationException {
    Field field = DockerContainersManager.class.getDeclaredField("SHUTDOWN_HOOK");
    field.setAccessible(true);
    Thread shutdownHook = (Thread) field.get(null);

    // The JVM refuses to register the same hook twice, so this failure proves that the hook is registered
    assertThrowsExactly(IllegalArgumentException.class, () -> Runtime.getRuntime().addShutdownHook(shutdownHook));
  }

  @ParameterizedTest
  @CsvSource({"REDIS, VALKEY", "POSTGRES, MYSQL", "POSTGRES, MARIADB", "MYSQL, MARIADB"})
  void shouldRejectTypesWithTheSamePropertiesBeforeStartingAnything(ContainerType first, ContainerType second) {
    Set<ContainerType> containerTypes = EnumSet.of(first, second, ContainerType.WIREMOCK);

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.init(containerTypes));

    assertTrue(failure.getMessage().startsWith("%s and %s".formatted(first, second)), failure.getMessage());

    for (ContainerType containerType : ContainerType.values()) {
      assertFalse(ContainerRegistry.isEnabled(containerType));
    }
  }
}
