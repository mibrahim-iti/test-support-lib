package io.github.mibrahimiti.containers.internal.registry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.util.Assert;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.ParallelRunner;

/**
 * The containers that run at the moment and the ones among them that a test class uses. Tests ask {@code ContainerRegistry}, which only reads from here.
 */
public final class RunningContainers {
  private static final ConcurrentMap<ContainerType, GenericContainer<?>> containers = new ConcurrentHashMap<>();
  private static final ConcurrentMap<ContainerType, Boolean> enabled = new ConcurrentHashMap<>();
  // Whether a test class has ended and left its containers running since the last time everything was stopped
  private static final AtomicBoolean keptAfterUse = new AtomicBoolean();

  private RunningContainers() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Remembers a container that has just started, so that {@link #stopAll()} stops it. No test class uses it before {@link #register}.
   */
  public static void add(ContainerType type, GenericContainer<?> container) {
    Assert.notNull(type, "type must not be null");
    Assert.notNull(container, "container must not be null");

    containers.put(type, container);
  }

  /**
   * Ends the use of every container without stopping it. No container is enabled afterwards; {@link #findRunning(ContainerType)} still finds them, and
   * {@link #stopAll()} stops them.
   *
   * @param propertiesToKeep the system properties that an application of the ended test class still needs. They stay until {@link #stopAll()}
   */
  public static void endUse(Set<String> propertiesToKeep) {
    Assert.notNull(propertiesToKeep, "propertiesToKeep must not be null");

    keptAfterUse.set(true);
    enabled.clear();
    WireMockStubRegistry.clear();
    // The next test class gets the properties of the containers it asks for, not of everything that still runs
    SystemPropertyRegistry.restoreExcept(propertiesToKeep);
  }

  /**
   * The types that the test class that runs now uses, including the ones its {@code @Nested} classes have added.
   */
  public static Set<ContainerType> enabledTypes() {
    Set<ContainerType> types = EnumSet.noneOf(ContainerType.class);
    types.addAll(enabled.keySet());
    return types;
  }

  /**
   * The container of the given type, whether it runs and whether a test class uses it or not.
   */
  public static Optional<GenericContainer<?>> find(ContainerType containerType) {
    Assert.notNull(containerType, "containerType must not be null");

    return Optional.ofNullable(containers.get(containerType));
  }

  /**
   * A container of the given type that was started earlier and still runs, whether a test class uses it at the moment or not.
   */
  public static Optional<GenericContainer<?>> findRunning(ContainerType containerType) {
    Assert.notNull(containerType, "containerType must not be null");

    return find(containerType).filter(GenericContainer::isRunning);
  }

  /**
   * Whether an earlier test class has ended with {@link #endUse(Set)}, so its containers may still run and a Spring context may still hold their addresses.
   */
  public static boolean holdsKeptContainers() {
    return keptAfterUse.get();
  }

  public static boolean isEnabled(ContainerType type) {
    Assert.notNull(type, "type must not be null");

    return Boolean.TRUE.equals(enabled.get(type));
  }

  /**
   * The given types whose container was kept after {@link #endUse(Set)}, together with every other type that the same container serves: the AWS emulator
   * serves several, and it counts for an AWS service that no test class has used yet. A container that a test class uses at the moment, for any of its
   * types, is left out.
   */
  public static Set<ContainerType> keptTypesServedWith(Set<ContainerType> containerTypes) {
    Assert.notNull(containerTypes, "containerTypes must not be null");

    Set<ContainerType> keptTypes = EnumSet.noneOf(ContainerType.class);
    for (ContainerType containerType : containerTypes) {
      containerThatWouldServe(containerType)
          .map(container -> containers.keySet().stream().filter(type -> containers.get(type) == container).toList())
          .filter(servedTypes -> servedTypes.stream().noneMatch(RunningContainers::isEnabled))
          .ifPresent(keptTypes::addAll);
    }
    return keptTypes;
  }

  public static void register(ContainerType type, GenericContainer<?> container) {
    add(type, container);
    enabled.put(type, Boolean.TRUE);
  }

  /**
   * Stops the containers of the given types and forgets them. The other containers are not touched.
   *
   * @throws IllegalStateException when a container could not be stopped
   */
  public static void stop(Set<ContainerType> containerTypes) {
    Assert.notNull(containerTypes, "containerTypes must not be null");

    List<GenericContainer<?>> toStop = new ArrayList<>();
    for (ContainerType containerType : containerTypes) {
      GenericContainer<?> container = containers.remove(containerType);
      if (container != null) {
        toStop.add(container);
      }
      enabled.remove(containerType);
    }

    report(stopEach(toStop));
  }

  /**
   * Stops every container and forgets it, including the ones that were kept after {@link #endUse(Set)}. A container that cannot be stopped does not keep the
   * others running: all of them are stopped and forgotten first.
   *
   * @throws IllegalStateException when a container could not be stopped
   */
  public static void stopAll() {
    List<Throwable> failures = stopEach(containers.values());

    containers.clear();
    enabled.clear();
    keptAfterUse.set(false);
    // The stubs live in the WireMock container that has just stopped, so the annotations they came from go as well
    WireMockStubRegistry.clear();
    // The addresses of the stopped containers must not reach the test classes that run next
    SystemPropertyRegistry.restore();

    report(failures);
  }

  /**
   * The container that a start of the given type would use: its own, or for an AWS service the emulator that runs for another AWS service.
   */
  private static Optional<GenericContainer<?>> containerThatWouldServe(ContainerType containerType) {
    Optional<GenericContainer<?>> container = find(containerType);
    if (container.isPresent() || !containerType.isAwsService()) {
      return container;
    }
    return Arrays.stream(ContainerType.values()).filter(ContainerType::isAwsService).flatMap(awsService -> find(awsService).stream()).findFirst();
  }

  private static void report(List<Throwable> failures) {
    if (!failures.isEmpty()) {
      String message = "%d container(s) could not be stopped: %s".formatted(failures.size(), failures.get(0));
      IllegalStateException failure = new IllegalStateException(message, failures.get(0));
      failures.stream().skip(1).forEach(failure::addSuppressed);
      throw failure;
    }
  }

  /**
   * Stops every given container side by side, also when one of them cannot be stopped, and returns what went wrong.
   */
  private static List<Throwable> stopEach(Collection<GenericContainer<?>> toStop) {
    // The AWS emulator is registered once per AWS service and must be stopped once
    Set<GenericContainer<?>> distinctContainers = Collections.newSetFromMap(new IdentityHashMap<>());
    distinctContainers.addAll(toStop);

    List<Runnable> stops = new ArrayList<>();
    for (GenericContainer<?> container : distinctContainers) {
      stops.add(() -> {
        if (container.isRunning()) {
          container.stop();
        }
      });
    }
    return ParallelRunner.failuresOf(stops).stream().map(ParallelRunner.Failure::cause).toList();
  }
}
