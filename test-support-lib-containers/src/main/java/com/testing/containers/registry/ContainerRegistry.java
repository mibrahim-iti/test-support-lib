package com.testing.containers.registry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;
import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.testing.containers.common.AwsEmulatorContainer;
import com.testing.containers.common.WireMockContainer;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.exceptions.ContainerNotEnabledException;

public final class ContainerRegistry {
  private static final ConcurrentMap<ContainerType, GenericContainer<?>> containers = new ConcurrentHashMap<>();
  private static final ConcurrentMap<ContainerType, Boolean> enabled = new ConcurrentHashMap<>();
  // Whether a test class has ended and left its containers running since the last time everything was stopped
  private static final AtomicBoolean keptAfterRelease = new AtomicBoolean();

  private ContainerRegistry() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Stops every container and forgets it, including the ones that were kept after {@link #release()}. A container that cannot be stopped does not keep the
   * others running: all of them are stopped and forgotten first.
   *
   * @throws IllegalStateException when a container could not be stopped
   */
  public static void cleanup() {
    List<RuntimeException> failures = stopAll(containers.values());

    containers.clear();
    enabled.clear();
    keptAfterRelease.set(false);
    // The stubs live in the WireMock container that has just stopped, so the configs they came from go as well
    AnnotationConfigRegistry.clear();
    // The addresses of the stopped containers must not reach the test classes that run next
    SystemPropertyRegistry.restore();

    report(failures);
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
   * A container of the given type that was started earlier and still runs, whether a test class uses it at the moment or not.
   */
  public static Optional<GenericContainer<?>> findRunning(ContainerType containerType) {
    GenericContainer<?> container = containers.get(containerType);
    return container != null && container.isRunning() ? Optional.of(container) : Optional.empty();
  }

  public static GenericContainer<?> get(ContainerType containerType) {
    if (Boolean.FALSE.equals(enabled.getOrDefault(containerType, Boolean.FALSE))) {
      throw new ContainerNotEnabledException(containerType.getName() + " container is not enabled");
    }

    return containers.computeIfAbsent(containerType, t -> {
      throw new ContainerNotEnabledException(t.getName() + " container is registered as enabled but not found");
    });
  }

  public static ArtemisContainer getArtemis() {
    return (ArtemisContainer) get(ContainerType.ARTEMIS);
  }

  /**
   * The emulator that serves the given AWS service. Every AWS service is served by the same emulator.
   *
   * @throws IllegalArgumentException when the type is not an AWS service
   */
  public static AwsEmulatorContainer getAwsEmulator(ContainerType awsService) {
    if (!awsService.isAwsService()) {
      throw new IllegalArgumentException(awsService.getName() + " is not an AWS service");
    }
    return (AwsEmulatorContainer) get(awsService);
  }

  public static AwsEmulatorContainer getCognito() {
    return getAwsEmulator(ContainerType.COGNITO);
  }

  public static AwsEmulatorContainer getDynamoDb() {
    return getAwsEmulator(ContainerType.DYNAMODB);
  }

  public static AwsEmulatorContainer getLambda() {
    return getAwsEmulator(ContainerType.LAMBDA);
  }

  public static AwsEmulatorContainer getParameterStore() {
    return getAwsEmulator(ContainerType.PARAMETER_STORE);
  }

  public static PostgreSQLContainer getPostgres() {
    return (PostgreSQLContainer) get(ContainerType.POSTGRES);
  }

  public static AwsEmulatorContainer getS3() {
    return getAwsEmulator(ContainerType.S3);
  }

  public static AwsEmulatorContainer getSecretsManager() {
    return getAwsEmulator(ContainerType.SECRETS_MANAGER);
  }

  public static AwsEmulatorContainer getSes() {
    return getAwsEmulator(ContainerType.SES);
  }

  public static AwsEmulatorContainer getSns() {
    return getAwsEmulator(ContainerType.SNS);
  }

  public static AwsEmulatorContainer getSqs() {
    return getAwsEmulator(ContainerType.SQS);
  }

  public static AwsEmulatorContainer getSts() {
    return getAwsEmulator(ContainerType.STS);
  }

  public static WireMockContainer getWireMock() {
    return (WireMockContainer) get(ContainerType.WIREMOCK);
  }

  /**
   * Whether an earlier test class has ended with {@link #release()}, so its containers may still run and a Spring context may still hold their addresses.
   */
  public static boolean holdsKeptContainers() {
    return keptAfterRelease.get();
  }

  public static boolean isEnabled(ContainerType type) {
    return Boolean.TRUE.equals(enabled.get(type));
  }

  /**
   * The given types whose container was kept after {@link #release()}, together with every other type that the same container serves: the AWS emulator
   * serves several, and it counts for an AWS service that no test class has used yet. A container that a test class uses at the moment, for any of its
   * types, is left out.
   */
  public static Set<ContainerType> keptTypesServedWith(Set<ContainerType> containerTypes) {
    Set<ContainerType> keptTypes = EnumSet.noneOf(ContainerType.class);
    for (ContainerType containerType : containerTypes) {
      GenericContainer<?> container = containerThatWouldServe(containerType);
      List<ContainerType> servedTypes = containers.keySet().stream().filter(type -> containers.get(type) == container).toList();
      if (container != null && servedTypes.stream().noneMatch(ContainerRegistry::isEnabled)) {
        keptTypes.addAll(servedTypes);
      }
    }
    return keptTypes;
  }

  public static synchronized void register(ContainerType type, GenericContainer<?> container) {
    containers.put(type, container);
    enabled.put(type, Boolean.TRUE);
  }

  /**
   * Ends the use of every container without stopping it. No container is enabled afterwards; {@link #findRunning(ContainerType)} still finds them, and
   * {@link #cleanup()} stops them.
   */
  public static void release() {
    keptAfterRelease.set(true);
    enabled.clear();
    AnnotationConfigRegistry.clear();
    // The next test class gets the properties of the containers it asks for, not of everything that still runs
    SystemPropertyRegistry.restore();
  }

  /**
   * Stops the containers of the given types and forgets them. The other containers are not touched.
   *
   * @throws IllegalStateException when a container could not be stopped
   */
  public static void stop(Set<ContainerType> containerTypes) {
    List<GenericContainer<?>> toStop = new ArrayList<>();
    for (ContainerType containerType : containerTypes) {
      GenericContainer<?> container = containers.remove(containerType);
      if (container != null) {
        toStop.add(container);
      }
      enabled.remove(containerType);
    }

    report(stopAll(toStop));
  }

  /**
   * The container that a start of the given type would use: its own, or for an AWS service the emulator that runs for another AWS service.
   */
  private static @Nullable GenericContainer<?> containerThatWouldServe(ContainerType containerType) {
    GenericContainer<?> container = containers.get(containerType);
    if (container != null || !containerType.isAwsService()) {
      return container;
    }
    return ContainerType.awsServices().stream().map(containers::get).filter(Objects::nonNull).findFirst().orElse(null);
  }

  private static void report(List<RuntimeException> failures) {
    if (!failures.isEmpty()) {
      String message = "%d container(s) could not be stopped: %s".formatted(failures.size(), failures.get(0));
      IllegalStateException failure = new IllegalStateException(message, failures.get(0));
      failures.stream().skip(1).forEach(failure::addSuppressed);
      throw failure;
    }
  }

  /**
   * Stops every given container, also when one of them cannot be stopped, and returns what went wrong.
   */
  private static List<RuntimeException> stopAll(Collection<GenericContainer<?>> toStop) {
    // The AWS emulator is registered once per AWS service and must be stopped once
    Set<GenericContainer<?>> distinctContainers = Collections.newSetFromMap(new IdentityHashMap<>());
    distinctContainers.addAll(toStop);

    List<RuntimeException> failures = new ArrayList<>();
    for (GenericContainer<?> container : distinctContainers) {
      try {
        if (container.isRunning()) {
          container.stop();
        }
      } catch (RuntimeException failure) {
        failures.add(failure);
      }
    }
    return failures;
  }
}
