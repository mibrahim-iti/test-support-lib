package io.github.mibrahimiti.containers.internal.services;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.testcontainers.containers.ContainerFetchException;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.ParallelRunner;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Starts the containers of a test class together: afterwards all of them run, or none of them.
 */
public final class ContainerStarts {
  private static final String CHECK_THE_IMAGE = ". Check the name and the version of the image, and whether this computer can reach its registry";
  private static final String NO_DOCKER = """
      No container started, because Testcontainers found no Docker. Start Docker, or the container runtime that you use instead of it, and run the tests \
      again. The log says where Testcontainers looked\
      """;
  // What Testcontainers says: the first text for the first container, the second one for every container after it
  private static final List<String> NO_DOCKER_TEXTS = List.of("Could not find a valid Docker environment", "attempts to find a Docker environment failed");

  private ContainerStarts() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Starts the containers side by side, so the wait is as long as the slowest start and not as long as all starts together. When one of them does not start,
   * the others stop again: the test class does not run, and JUnit does not always tell the library that such a class has ended.
   *
   * @throws IllegalStateException when a container did not start. The message names each of them with the reason; the first failure is the cause and the
   *                               others are suppressed. Also when the calling thread was interrupted while it waited
   */
  public static void run(List<ContainerStart> starts) {
    Assert.notNull(starts, "starts must not be null");

    Map<ContainerStart, Throwable> failures = ParallelRunner.failuresOf(starts);
    if (!failures.isEmpty()) {
      List<Throwable> reasons = List.copyOf(failures.values());
      IllegalStateException failure = new IllegalStateException(messageOf(failures, starts.size()), reasons.get(0));
      reasons.stream().skip(1).forEach(failure::addSuppressed);
      throw stopped(starts, failure);
    }
    if (Thread.currentThread().isInterrupted()) {
      throw stopped(starts, new IllegalStateException("Interrupted while the containers were starting"));
    }
  }

  /**
   * The failure and what caused it, from the outside to the inside.
   */
  private static Stream<Throwable> causesOf(Throwable failure) {
    return Stream.iterate(failure, Objects::nonNull, Throwable::getCause);
  }

  private static boolean isWithoutDocker(Throwable failure) {
    String reason = reasonOf(failure);
    return NO_DOCKER_TEXTS.stream().anyMatch(reason::contains);
  }

  private static String lineOf(ContainerStart start, Throwable failure) {
    String types = start.containerTypes().stream().map(ContainerType::name).collect(Collectors.joining(", "));
    String advice = causesOf(failure).anyMatch(ContainerFetchException.class::isInstance) ? CHECK_THE_IMAGE : "";
    return "- %s with %s: %s%s".formatted(types, start.image(), reasonOf(failure), advice);
  }

  private static String messageOf(Map<ContainerStart, Throwable> failures, int starts) {
    if (failures.values().stream().allMatch(ContainerStarts::isWithoutDocker)) {
      return NO_DOCKER;
    }
    String summary = "%d of %d containers did not start:".formatted(failures.size(), starts);
    return Stream.concat(Stream.of(summary), failures.entrySet().stream().map(failure -> lineOf(failure.getKey(), failure.getValue())))
        .collect(Collectors.joining("\n"));
  }

  /**
   * The message of the innermost failure that has one. Testcontainers wraps the reason several times, and the outer messages only say that a start failed.
   */
  private static String reasonOf(Throwable failure) {
    return causesOf(failure).flatMap(cause -> Stream.ofNullable(cause.getMessage()))
        .filter(message -> !message.isBlank())
        .reduce((outer, inner) -> inner)
        .map(String::strip)
        .orElseGet(failure::toString);
  }

  /**
   * Stops what the given starts have started.
   *
   * @return the given failure. A container that could not be stopped is added to it, because the failed start matters more
   */
  private static IllegalStateException stopped(List<ContainerStart> starts, IllegalStateException failure) {
    Set<ContainerType> containerTypes = EnumSet.noneOf(ContainerType.class);
    starts.forEach(start -> containerTypes.addAll(start.containerTypes()));
    try {
      RunningContainers.stop(containerTypes);
    } catch (IllegalStateException stopFailure) {
      failure.addSuppressed(stopFailure);
    }
    return failure;
  }
}
