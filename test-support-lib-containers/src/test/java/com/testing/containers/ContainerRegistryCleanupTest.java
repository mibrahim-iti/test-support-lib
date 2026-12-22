package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;

import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.registry.SystemPropertyRegistry;

/**
 * A container that cannot be stopped must not keep the other containers running or leave the registry in the state of the test class that has ended.
 */
class ContainerRegistryCleanupTest {
  private static final String PROPERTY = "test-support-lib.cleanup";

  @AfterEach
  void forgetContainers() {
    ContainerRegistry.cleanup();
    System.clearProperty(PROPERTY);
  }

  @Test
  void shouldReportEveryContainerThatCannotBeStopped() {
    ContainerRegistry.register(ContainerType.POSTGRES, new StubContainer(true));
    ContainerRegistry.register(ContainerType.REDIS, new StubContainer(true));

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, ContainerRegistry::cleanup);

    assertEquals(1, failure.getSuppressed().length);
  }

  @Test
  void shouldStopAContainerOnceWhenItServesSeveralTypes() {
    StubContainer emulator = new StubContainer(false);
    ContainerRegistry.register(ContainerType.S3, emulator);
    ContainerRegistry.register(ContainerType.SQS, emulator);

    ContainerRegistry.cleanup();

    assertEquals(1, emulator.stops);
  }

  @Test
  void shouldStopAndForgetEveryContainerWhenOneCannotBeStopped() {
    StubContainer broken = new StubContainer(true);
    StubContainer healthy = new StubContainer(false);
    ContainerRegistry.register(ContainerType.POSTGRES, broken);
    ContainerRegistry.register(ContainerType.REDIS, healthy);
    SystemPropertyRegistry.set(Map.of(PROPERTY, "address of a container"));

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, ContainerRegistry::cleanup);

    assertSame(broken.failure, failure.getCause());
    assertEquals(1, healthy.stops);
    assertFalse(ContainerRegistry.isEnabled(ContainerType.POSTGRES));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.REDIS));
    assertNull(System.getProperty(PROPERTY));
  }

  /**
   * Counts as running without Docker, and fails to stop when asked to.
   */
  static class StubContainer extends GenericContainer<StubContainer> {
    private final boolean failsToStop;
    private final RuntimeException failure = new IllegalStateException("Docker did not answer");
    private int stops;

    StubContainer(boolean failsToStop) {
      super("postgres:18.3-alpine");
      this.failsToStop = failsToStop;
    }

    @Override
    public boolean isRunning() {
      return stops == 0;
    }

    @Override
    public void stop() {
      stops++;
      if (failsToStop) {
        throw failure;
      }
    }
  }
}
