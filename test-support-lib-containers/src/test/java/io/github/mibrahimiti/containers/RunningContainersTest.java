package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.Map;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.ContainerImage;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.registry.SystemPropertyRegistry;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * A container that cannot be stopped must not keep the other containers running or leave the registry in the state of the test class that has ended.
 */
class RunningContainersTest {
  private static final String PROPERTY = "test-support-lib.cleanup";

  @AfterEach
  void forgetContainers() {
    RunningContainers.stopAll();
    System.clearProperty(PROPERTY);
  }

  @Test
  void shouldReportEveryContainerThatCannotBeStopped() {
    RunningContainers.register(ContainerType.POSTGRES, new StubContainer(true));
    RunningContainers.register(ContainerType.REDIS, new StubContainer(true));

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, RunningContainers::stopAll);

    assertEquals(1, failure.getSuppressed().length);
  }

  @Test
  void shouldStopAContainerOnceWhenItServesSeveralTypes() {
    StubContainer emulator = new StubContainer(false);
    RunningContainers.register(ContainerType.S3, emulator);
    RunningContainers.register(ContainerType.SQS, emulator);

    RunningContainers.stopAll();

    assertEquals(1, emulator.stops);
  }

  @Test
  void shouldStopTheContainersSideBySide() {
    CyclicBarrier bothAreStopping = new CyclicBarrier(2);
    RunningContainers.register(ContainerType.POSTGRES, new WaitingContainer(bothAreStopping));
    RunningContainers.register(ContainerType.REDIS, new WaitingContainer(bothAreStopping));

    // One after the other, the first stop would wait for the second one until it gives up
    assertDoesNotThrow(RunningContainers::stopAll);
  }

  @Test
  void shouldStopAndForgetEveryContainerWhenOneCannotBeStopped() {
    StubContainer broken = new StubContainer(true);
    StubContainer healthy = new StubContainer(false);
    RunningContainers.register(ContainerType.POSTGRES, broken);
    RunningContainers.register(ContainerType.REDIS, healthy);
    SystemPropertyRegistry.set(Map.of(PROPERTY, "address of a container"));

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, RunningContainers::stopAll);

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
      super(ContainerImage.POSTGRES.getImageName().value());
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

  /**
   * Stops only when another container stops at the same time.
   */
  static class WaitingContainer extends GenericContainer<WaitingContainer> {
    private final CyclicBarrier othersAreStopping;

    WaitingContainer(CyclicBarrier othersAreStopping) {
      super(ContainerImage.POSTGRES.getImageName().value());
      this.othersAreStopping = othersAreStopping;
    }

    @Override
    public boolean isRunning() {
      return true;
    }

    @Override
    public void stop() {
      try {
        othersAreStopping.await(30, TimeUnit.SECONDS);
      } catch (InterruptedException | BrokenBarrierException | TimeoutException e) {
        throw new IllegalStateException("No other container was stopping", e);
      }
    }
  }
}
