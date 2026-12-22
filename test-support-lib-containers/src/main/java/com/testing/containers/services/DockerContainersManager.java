package com.testing.containers.services;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.testing.containers.common.AwsEmulatorContainer;
import com.testing.containers.common.CommonTestContainers;
import com.testing.containers.common.WireMockContainer;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;

public final class DockerContainersManager {
  private static final EnumMap<ContainerType, Runnable> INIT_ACTIONS = new EnumMap<>(ContainerType.class);
  // Stops containers that are still running when the JVM exits, for example after a test run was aborted
  private static final Thread SHUTDOWN_HOOK = new Thread(ContainerRegistry::cleanup, "test-containers-shutdown");
  private static final ReentrantLock lock = new ReentrantLock(true);

  static {
    Runtime.getRuntime().addShutdownHook(SHUTDOWN_HOOK);

    INIT_ACTIONS.put(ContainerType.ARTEMIS, DockerContainersManager::initArtemis);
    INIT_ACTIONS.put(ContainerType.POSTGRES, DockerContainersManager::initPostgres);
    INIT_ACTIONS.put(ContainerType.REDIS, DockerContainersManager::initRedis);
    INIT_ACTIONS.put(ContainerType.VALKEY, DockerContainersManager::initValkey);
    INIT_ACTIONS.put(ContainerType.WIREMOCK, DockerContainersManager::initWireMock);
  }

  private DockerContainersManager() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Starts the given containers. A container type that is already running is left as it is, so calling this again for the same types starts nothing new.
   *
   * @throws IllegalStateException when REDIS and VALKEY would run at the same time
   */
  public static void init(Set<ContainerType> containerTypes) {
    lock.lock();
    try {
      rejectRedisTogetherWithValkey(containerTypes);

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
      ContainerRegistry.register(awsService, container);
      PropertyConfigurationService.configureAwsService(awsService, container);
    }
  }

  private static void initArtemis() {
    if (ContainerRegistry.isEnabled(ContainerType.ARTEMIS)) {
      return;
    }

    ArtemisContainer container = CommonTestContainers.artemis();
    container.start();
    ContainerRegistry.register(ContainerType.ARTEMIS, container);
    PropertyConfigurationService.configureArtemis(container);
  }

  private static void initPostgres() {
    if (ContainerRegistry.isEnabled(ContainerType.POSTGRES)) {
      return;
    }

    PostgreSQLContainer container = CommonTestContainers.postgres();
    container.start();
    ContainerRegistry.register(ContainerType.POSTGRES, container);
    PropertyConfigurationService.configurePostgres(container);
  }

  private static void initRedis() {
    if (ContainerRegistry.isEnabled(ContainerType.REDIS)) {
      return;
    }

    GenericContainer<?> container = CommonTestContainers.redis();
    container.start();
    ContainerRegistry.register(ContainerType.REDIS, container);
    PropertyConfigurationService.configureRedis(container);
  }

  private static void initValkey() {
    if (ContainerRegistry.isEnabled(ContainerType.VALKEY)) {
      return;
    }

    GenericContainer<?> container = CommonTestContainers.valkey();
    container.start();
    ContainerRegistry.register(ContainerType.VALKEY, container);
    PropertyConfigurationService.configureRedis(container);
  }

  private static void initWireMock() {
    if (ContainerRegistry.isEnabled(ContainerType.WIREMOCK)) {
      return;
    }

    WireMockContainer container = CommonTestContainers.wiremock();
    container.start();
    ContainerRegistry.register(ContainerType.WIREMOCK, container);
    PropertyConfigurationService.configureWireMock(container);
  }

  /**
   * One emulator serves every AWS service, so an emulator that already runs for one service is used for the next one as well.
   */
  private static AwsEmulatorContainer runningOrNewAwsEmulator() {
    for (ContainerType awsService : ContainerType.awsServices()) {
      if (ContainerRegistry.isEnabled(awsService)) {
        return (AwsEmulatorContainer) ContainerRegistry.get(awsService);
      }
    }

    AwsEmulatorContainer container = CommonTestContainers.awsEmulator();
    container.start();
    PropertyConfigurationService.configureAwsEmulator(container);
    return container;
  }

  private static void rejectRedisTogetherWithValkey(Set<ContainerType> containerTypes) {
    boolean redis = containerTypes.contains(ContainerType.REDIS) || ContainerRegistry.isEnabled(ContainerType.REDIS);
    boolean valkey = containerTypes.contains(ContainerType.VALKEY) || ContainerRegistry.isEnabled(ContainerType.VALKEY);

    if (redis && valkey) {
      throw new IllegalStateException("REDIS and VALKEY are configured through the same Spring properties, so only one of them can run at a time");
    }
  }
}
