package com.testing.containers.services;

import java.util.EnumMap;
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
    INIT_ACTIONS.put(ContainerType.DYNAMODB, () -> {
    }); // handled in initAwsEmulator
    INIT_ACTIONS.put(ContainerType.SQS, () -> {
    });      // handled in initAwsEmulator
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

      // Initialize single containers
      containerTypes.forEach(containerType -> {
        if (containerType != ContainerType.DYNAMODB && containerType != ContainerType.SQS) {
          Runnable action = INIT_ACTIONS.get(containerType);
          if (Objects.nonNull(action)) {
            action.run();
          }
        }
      });

      // Initialize the AWS emulator if either DYNAMODB or SQS is containerTypes
      boolean dynamodb = containerTypes.contains(ContainerType.DYNAMODB);
      boolean sqs = containerTypes.contains(ContainerType.SQS);
      if (dynamodb || sqs) {
        initAwsEmulator(dynamodb, sqs);
      }

    } finally {
      lock.unlock();
    }
  }

  private static void initAwsEmulator(boolean dynamodbRequested, boolean sqsRequested) {
    boolean dynamodb = dynamodbRequested && !ContainerRegistry.isEnabled(ContainerType.DYNAMODB);
    boolean sqs = sqsRequested && !ContainerRegistry.isEnabled(ContainerType.SQS);
    if (!dynamodb && !sqs) {
      return;
    }

    AwsEmulatorContainer container = runningOrNewAwsEmulator();

    if (dynamodb) {
      ContainerRegistry.register(ContainerType.DYNAMODB, container);
      PropertyConfigurationService.configureDynamoDB(container);
    }
    if (sqs) {
      ContainerRegistry.register(ContainerType.SQS, container);
      PropertyConfigurationService.configureSQS(container);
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
    if (ContainerRegistry.isEnabled(ContainerType.DYNAMODB)) {
      return ContainerRegistry.getDynamoDb();
    }
    if (ContainerRegistry.isEnabled(ContainerType.SQS)) {
      return ContainerRegistry.getSqs();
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
