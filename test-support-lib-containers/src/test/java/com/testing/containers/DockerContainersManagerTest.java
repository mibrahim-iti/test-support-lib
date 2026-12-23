package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.internal.services.DockerContainersManager;
import com.testing.containers.internal.services.LibrarySettings;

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

  @Test
  void shouldRejectRedisTogetherWithValkeyBeforeStartingAnything() {
    Set<ContainerType> containerTypes = EnumSet.of(ContainerType.REDIS, ContainerType.VALKEY, ContainerType.POSTGRES);

    assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.init(containerTypes));

    for (ContainerType containerType : ContainerType.values()) {
      assertFalse(ContainerRegistry.isEnabled(containerType));
    }
  }
}
