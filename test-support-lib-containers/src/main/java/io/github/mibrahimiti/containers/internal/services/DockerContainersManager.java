package io.github.mibrahimiti.containers.internal.services;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.CommonTestContainers;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.registry.SystemPropertyRegistry;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

public final class DockerContainersManager {
  private static final EnumMap<ContainerType, Runnable> INIT_ACTIONS = new EnumMap<>(ContainerType.class);
  private static final String MIXED_SETTINGS = """
      %s is false for the test class that ends now, and an earlier test class kept its containers, so they were kept here as well. \
      The setting must be the same for the whole test run: put it where every test class sees it, for example in test-support-lib.yml\
      """.formatted(LibrarySettings.KEEP_CONTAINERS);
  // Stops containers that are still running when the JVM exits, for example after a test run was aborted
  private static final Thread SHUTDOWN_HOOK = new Thread(RunningContainers::stopAll, "test-containers-shutdown");
  private static final ReentrantLock lock = new ReentrantLock(true);

  static {
    Runtime.getRuntime().addShutdownHook(SHUTDOWN_HOOK);

    INIT_ACTIONS.put(ContainerType.ARTEMIS, () -> init(ContainerType.ARTEMIS, CommonTestContainers::artemis));
    INIT_ACTIONS.put(ContainerType.POSTGRES, () -> init(ContainerType.POSTGRES, CommonTestContainers::postgres));
    INIT_ACTIONS.put(ContainerType.REDIS, () -> init(ContainerType.REDIS, CommonTestContainers::redis));
    INIT_ACTIONS.put(ContainerType.VALKEY, () -> init(ContainerType.VALKEY, CommonTestContainers::valkey));
    INIT_ACTIONS.put(ContainerType.WIREMOCK, () -> init(ContainerType.WIREMOCK, CommonTestContainers::wiremock));
  }

  private DockerContainersManager() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Starts the given containers. A container type that is already running is left as it is, so calling this again for the same types starts nothing new. A
   * container that was kept after {@link #endUse(Optional)} is used again and not started a second time.
   *
   * @throws IllegalStateException when REDIS and VALKEY would run at the same time
   */
  public static void init(Set<ContainerType> containerTypes) {
    init(containerTypes, false);
  }

  /**
   * Starts the given containers, see {@link #init(Set)}.
   *
   * @param freshContainers {@code true} to replace a kept container by a new one, so the test class gets containers that no earlier class has used. The
   *                        Spring contexts that were built with a replaced container are discarded. A container that is in use at the moment stays.
   * @throws IllegalStateException when REDIS and VALKEY would run at the same time, or when a replaced container could not be stopped
   */
  public static void init(Set<ContainerType> containerTypes, boolean freshContainers) {
    lock.lock();
    try {
      // A setting that cannot be read is reported here, before anything runs, and not when the test class ends
      LibrarySettings.requireReadable();
      rejectRedisTogetherWithValkey(containerTypes);
      if (freshContainers) {
        replaceKeptContainers(containerTypes);
      }

      List<Runnable> starts = new ArrayList<>();
      for (ContainerType containerType : containerTypes) {
        Runnable action = INIT_ACTIONS.get(containerType);
        if (Objects.nonNull(action)) {
          starts.add(action);
        }
      }
      // The AWS services have no action of their own: one emulator serves all of them
      starts.add(() -> initAwsEmulator(containerTypes));

      // The containers start side by side, so the wait is as long as the slowest start and not as long as all starts together
      ParallelRunner.run(starts);
    } finally {
      lock.unlock();
    }
  }

  /**
   * Whether the containers outlive the test class that ends now. Once a class has kept its containers, every later class keeps them too, whatever its own
   * setting says: a Spring context of the earlier class may still hold their addresses.
   *
   * @param keepContainers the setting as the test class sees it, see {@link LibrarySettings}
   */
  public static boolean keepsContainers(Optional<Boolean> keepContainers) {
    return RunningContainers.holdsKeptContainers() || keepContainers.orElse(false);
  }

  /**
   * Ends the use of the containers by a test class or test method. They stop, unless they are kept, see {@link #keepsContainers(Optional)}: then they keep
   * running for the next test class, and only the WireMock container is emptied, because its stubs came from the test class that has ended.
   *
   * @param keepContainers the setting as the test class sees it, see {@link LibrarySettings}
   * @throws IllegalStateException when a container could not be stopped, or when the setting is {@code false} although an earlier test class kept its
   *                               containers. The use of the containers has ended all the same
   */
  public static void endUse(Optional<Boolean> keepContainers) {
    lock.lock();
    try {
      boolean contradictsAnEarlierClass = RunningContainers.holdsKeptContainers() && !keepContainers.orElse(true);

      if (!keepsContainers(keepContainers)) {
        WireMockStubManager.forgetMethodStubs();
        RunningContainers.stopAll();
        return;
      }
      try {
        WireMockStubManager.reset();
      } finally {
        // Also when the WireMock container does not answer: the next test class must not find the containers of this one in use
        RunningContainers.endUse();
      }
      if (contradictsAnEarlierClass) {
        throw new IllegalStateException(MIXED_SETTINGS);
      }
    } finally {
      lock.unlock();
    }
  }

  private static void init(ContainerType containerType, Supplier<? extends GenericContainer<?>> newContainer) {
    if (ContainerRegistry.isEnabled(containerType)) {
      return;
    }

    // A kept container has the address that a reused Spring context was built with, so it must be this one and not a new one
    GenericContainer<?> container = RunningContainers.findRunning(containerType).orElseGet(() -> start(newContainer.get()));
    register(containerType, container);
  }

  private static void initAwsEmulator(Set<ContainerType> containerTypes) {
    List<ContainerType> awsServices = containerTypes.stream()
        .filter(ContainerType::isAwsService)
        .filter(awsService -> !ContainerRegistry.isEnabled(awsService))
        .toList();
    if (awsServices.isEmpty()) {
      return;
    }

    AwsEmulatorContainer container = runningOrNewAwsEmulator();
    for (ContainerType awsService : awsServices) {
      register(awsService, container);
    }
  }

  private static void replaceKeptContainers(Set<ContainerType> containerTypes) {
    Set<ContainerType> replacedTypes = RunningContainers.keptTypesServedWith(containerTypes);

    // The contexts close first, while the containers they are connected to still run
    KeptApplicationContexts.discard(replacedTypes);
    RunningContainers.stop(replacedTypes);
  }

  /**
   * One emulator serves every AWS service, so an emulator that already runs for one service is used for the next one as well, also when it was kept from an
   * earlier test class.
   */
  private static AwsEmulatorContainer runningOrNewAwsEmulator() {
    for (ContainerType containerType : ContainerType.values()) {
      if (containerType.isAwsService() && RunningContainers.findRunning(containerType).orElse(null) instanceof AwsEmulatorContainer emulator) {
        return emulator;
      }
    }

    AwsEmulatorContainer container = CommonTestContainers.awsEmulator();
    container.start();
    return container;
  }

  private static void register(ContainerType containerType, GenericContainer<?> container) {
    RunningContainers.register(containerType, container);
    SystemPropertyRegistry.set(ContainerProperties.of(containerType));
  }

  private static void rejectRedisTogetherWithValkey(Set<ContainerType> containerTypes) {
    boolean redis = containerTypes.contains(ContainerType.REDIS) || ContainerRegistry.isEnabled(ContainerType.REDIS);
    boolean valkey = containerTypes.contains(ContainerType.VALKEY) || ContainerRegistry.isEnabled(ContainerType.VALKEY);

    if (redis && valkey) {
      throw new IllegalStateException("REDIS and VALKEY are configured through the same Spring properties, so only one of them can run at a time");
    }
  }

  private static GenericContainer<?> start(GenericContainer<?> container) {
    container.start();
    return container;
  }
}
