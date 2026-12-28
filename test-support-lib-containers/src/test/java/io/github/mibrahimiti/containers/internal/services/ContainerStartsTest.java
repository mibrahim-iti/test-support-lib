package io.github.mibrahimiti.containers.internal.services;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.ContainerFetchException;
import org.testcontainers.containers.ContainerLaunchException;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;

/**
 * What happens when a container of a test class does not start, with containers that only pretend, so it needs no Docker.
 */
class ContainerStartsTest {
  private static final DockerImageName IMAGE = DockerImageName.parse("example/service:1.0");

  private static IllegalStateException failureOf(ContainerStart... starts) {
    return assertThrowsExactly(IllegalStateException.class, () -> ContainerStarts.run(List.of(starts)));
  }

  private static ContainerStart startOf(StubContainer container, ContainerType... containerTypes) {
    return new ContainerStart(List.of(containerTypes), IMAGE, () -> container);
  }

  @AfterEach
  void forgetContainers() {
    RunningContainers.stopAll();
  }

  @Test
  void shouldAdviseToCheckAnImageThatCannotBeFetched() {
    RuntimeException notFound = new ContainerFetchException("Can't get Docker image", new IllegalArgumentException("manifest unknown\n"));

    IllegalStateException failure = failureOf(startOf(StubContainer.failingWith(notFound), ContainerType.WIREMOCK));

    assertEquals("""
        1 of 1 containers did not start:
        - WIREMOCK with example/service:1.0: manifest unknown. Check the name and the version of the image, and whether this computer can reach its registry\
        """, failure.getMessage());
  }

  @Test
  void shouldKeepAContainerThatRanBefore() {
    StubContainer earlier = StubContainer.working();
    earlier.start();
    RunningContainers.register(ContainerType.MYSQL, earlier);

    failureOf(startOf(StubContainer.failingWith(new ContainerLaunchException("no")), ContainerType.WIREMOCK));

    assertTrue(earlier.isRunning());
    assertTrue(RunningContainers.isEnabled(ContainerType.MYSQL));
  }

  @Test
  void shouldNameEveryContainerThatDidNotStart() {
    RuntimeException first = new ContainerLaunchException("Container startup failed", new IllegalStateException("port is not open"));
    RuntimeException second = new IllegalStateException();

    IllegalStateException failure = failureOf(startOf(StubContainer.failingWith(first), ContainerType.WIREMOCK),
        startOf(StubContainer.working(), ContainerType.MYSQL),
        startOf(StubContainer.failingWith(second), ContainerType.S3, ContainerType.SQS));

    assertEquals("""
        2 of 3 containers did not start:
        - WIREMOCK with example/service:1.0: port is not open
        - S3, SQS with example/service:1.0: java.lang.IllegalStateException""", failure.getMessage());
    assertSame(first, failure.getCause());
    assertArrayEquals(new Throwable[] {second}, failure.getSuppressed());
  }

  @Test
  void shouldReportTheFailedStartAlsoWhenAnotherContainerCannotBeStopped() {
    RuntimeException failedStart = new ContainerLaunchException("no");

    IllegalStateException failure = failureOf(startOf(StubContainer.failingWith(failedStart), ContainerType.WIREMOCK),
        startOf(StubContainer.failingToStop(), ContainerType.MYSQL));

    assertSame(failedStart, failure.getCause());
    assertEquals(1, failure.getSuppressed().length);
    assertEquals(Optional.empty(), RunningContainers.find(ContainerType.MYSQL));
  }

  /**
   * Without Docker every container fails for the same reason, so the message says it once. The texts are the ones of Testcontainers.
   */
  @Test
  void shouldSayOnceThatThereIsNoDocker() {
    RuntimeException first = new IllegalStateException("Could not find a valid Docker environment. Please see logs and check configuration");
    RuntimeException second = new IllegalStateException("Previous attempts to find a Docker environment failed. Will not retry. Please see logs");

    IllegalStateException failure =
        failureOf(startOf(StubContainer.failingWith(first), ContainerType.WIREMOCK), startOf(StubContainer.failingWith(second), ContainerType.MYSQL));

    assertTrue(failure.getMessage().startsWith("No container started, because Testcontainers found no Docker. Start Docker"), failure.getMessage());
  }

  @Test
  void shouldStartEveryContainerAndLeaveItsUseToTheCaller() {
    StubContainer emulator = StubContainer.working();
    StubContainer wireMock = StubContainer.working();

    ContainerStarts.run(List.of(startOf(emulator, ContainerType.S3, ContainerType.SQS), startOf(wireMock, ContainerType.WIREMOCK)));

    assertEquals(Optional.of(emulator), RunningContainers.findRunning(ContainerType.S3));
    assertEquals(Optional.of(emulator), RunningContainers.findRunning(ContainerType.SQS));
    assertEquals(Optional.of(wireMock), RunningContainers.findRunning(ContainerType.WIREMOCK));
    assertTrue(RunningContainers.enabledTypes().isEmpty());
  }

  @Test
  void shouldStopTheOtherContainersWhenOneDoesNotStart() {
    StubContainer working = StubContainer.working();

    failureOf(startOf(working, ContainerType.MYSQL), startOf(StubContainer.failingWith(new ContainerLaunchException("no")), ContainerType.WIREMOCK));

    assertFalse(working.isRunning());
    assertEquals(Optional.empty(), RunningContainers.find(ContainerType.MYSQL));
  }

  @Test
  void shouldStopTheContainersWhenTheCallerIsInterrupted() {
    StubContainer working = StubContainer.working();
    Thread.currentThread().interrupt();
    try {
      failureOf(startOf(working, ContainerType.MYSQL));
      assertTrue(Thread.currentThread().isInterrupted());
    } finally {
      // The flag must not leak into the tests that run after this one
      Thread.interrupted();
    }

    assertFalse(working.isRunning());
  }

  /**
   * Starts and stops without Docker, or fails to.
   */
  private static final class StubContainer extends GenericContainer<StubContainer> {
    private final Runnable onStart;
    private final Runnable onStop;
    private volatile boolean running;

    private StubContainer(Runnable onStart, Runnable onStop) {
      super(IMAGE);
      this.onStart = onStart;
      this.onStop = onStop;
    }

    private static StubContainer failingToStop() {
      return new StubContainer(() -> {
      }, () -> {
        throw new IllegalStateException("Docker did not answer");
      });
    }

    private static StubContainer failingWith(RuntimeException failure) {
      return new StubContainer(() -> {
        throw failure;
      }, () -> {
      });
    }

    private static StubContainer working() {
      return new StubContainer(() -> {
      }, () -> {
      });
    }

    @Override
    public boolean isRunning() {
      return running;
    }

    @Override
    public void start() {
      onStart.run();
      running = true;
    }

    @Override
    public void stop() {
      running = false;
      onStop.run();
    }
  }
}
