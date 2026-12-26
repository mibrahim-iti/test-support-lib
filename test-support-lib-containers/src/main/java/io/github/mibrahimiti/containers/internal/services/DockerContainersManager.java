package io.github.mibrahimiti.containers.internal.services;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;

import org.springframework.core.env.Environment;
import org.springframework.util.Assert;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.CommonTestContainers;
import io.github.mibrahimiti.containers.internal.common.ContainerImage;
import io.github.mibrahimiti.containers.internal.common.ContainerStarter;
import io.github.mibrahimiti.containers.internal.common.ParallelRunner;
import io.github.mibrahimiti.containers.internal.model.ImageName;
import io.github.mibrahimiti.containers.internal.model.ProfileName;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.registry.SystemPropertyRegistry;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

public final class DockerContainersManager {
  private static final String CONTAINER_TYPES_REQUIRED = "containerTypes must not be null";
  private static final String IMAGE_FOUND_TOO_LATE = """
      %s is %s for the application, and the container runs %s. The containers start before Spring does, so the library finds an image only in \
      application.yaml, in the file of a profile that @ActiveProfiles or spring.profiles names, in test-support-lib.yml or in a system property. \
      A @Nested class uses the container of the class around it\
      """;
  private static final String IMAGE_OF_A_CONTAINER_IN_USE = """
      %s runs already with %s for this test class, so it cannot run with %s as well. Name the image on the outermost class\
      """;
  private static final String MIXED_SETTINGS = """
      %s is false for the test class that ends now, and an earlier test class kept its containers, so they were kept here as well. \
      The setting must be the same for the whole test run: put it where every test class sees it, for example in test-support-lib.yml\
      """.formatted(LibrarySettings.KEEP_CONTAINERS);
  // How a container of each type is created. The AWS services have no entry: one emulator serves all of them
  private static final Map<ContainerType, Function<DockerImageName, GenericContainer<?>>> NEW_CONTAINERS = new EnumMap<>(ContainerType.class);
  // Stops containers that are still running when the JVM exits, for example after a test run was aborted
  private static final Thread SHUTDOWN_HOOK = new Thread(RunningContainers::stopAll, "test-containers-shutdown");
  // An application has one data source and one cache under these names, so the containers of a group cannot serve the same test
  private static final List<Set<ContainerType>> TYPES_WITH_THE_SAME_PROPERTIES =
      List.of(EnumSet.of(ContainerType.MYSQL, ContainerType.POSTGRES), EnumSet.of(ContainerType.REDIS, ContainerType.VALKEY));
  // What was started last for each image of the library, which can be another version. The containers start on threads of their own
  private static final Map<ContainerImage, DockerImageName> startedImages = new ConcurrentHashMap<>();
  private static final ReentrantLock lock = new ReentrantLock(true);

  static {
    Runtime.getRuntime().addShutdownHook(SHUTDOWN_HOOK);

    NEW_CONTAINERS.put(ContainerType.ARTEMIS, CommonTestContainers::artemis);
    NEW_CONTAINERS.put(ContainerType.KAFKA, CommonTestContainers::kafka);
    NEW_CONTAINERS.put(ContainerType.MYSQL, CommonTestContainers::mysql);
    NEW_CONTAINERS.put(ContainerType.POSTGRES, CommonTestContainers::postgres);
    NEW_CONTAINERS.put(ContainerType.REDIS, CommonTestContainers::redis);
    NEW_CONTAINERS.put(ContainerType.VALKEY, CommonTestContainers::valkey);
    NEW_CONTAINERS.put(ContainerType.WIREMOCK, CommonTestContainers::wiremock);
  }

  private DockerContainersManager() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Starts the containers that the enabling annotations of a test class or test method ask for, see {@link #init(Set, Map, List, boolean)}.
   */
  public static void init(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, "testClassOrMethod must not be null");

    init(EnabledContainers.typesOf(testClassOrMethod), EnabledContainers.imagesOf(testClassOrMethod),
        ApplicationFiles.profilesOf(testClassOrMethod), EnabledContainers.asksForFreshContainers(testClassOrMethod));
  }

  /**
   * Starts the given containers with the images of the project or the library, see {@link #init(Set, Map, List, boolean)}.
   */
  public static void init(Set<ContainerType> containerTypes) {
    Assert.notNull(containerTypes, CONTAINER_TYPES_REQUIRED);

    init(containerTypes, Map.of(), List.of(), false);
  }

  /**
   * Starts the given containers. A container type that is already running is left as it is, so calling this again for the same types starts nothing new. A
   * container that was kept after {@link #endUse(KeepContainers)} is used again and not started a second time, unless it runs another image than the one
   * asked for. Then a new container replaces it.
   *
   * @param images          the images that annotations name for some of the types, see {@link ImageSettings}
   * @param profilesOfTest  the profiles that the test names itself, because their files can set images as well
   * @param freshContainers {@code true} to replace a kept container by a new one, so the test class gets containers that no earlier class has used. The
   *                        Spring contexts that were built with a replaced container are discarded. A container that is in use at the moment stays.
   * @throws IllegalStateException when two types with the same properties would run at the same time, when the project has no driver for a database, when an
   *                               annotation names another image for a container that is in use, or when a replaced container could not be stopped
   */
  public static void init(Set<ContainerType> containerTypes, Map<ContainerType, ImageName> images, List<ProfileName> profilesOfTest, boolean freshContainers) {
    Assert.notNull(containerTypes, CONTAINER_TYPES_REQUIRED);
    Assert.notNull(images, "images must not be null");
    Assert.notNull(profilesOfTest, "profilesOfTest must not be null");

    lock.lock();
    try {
      // A setting that cannot be read is reported here, before anything runs, and not when the test class ends
      LibrarySettings.requireReadable();
      ImageSettings.requireReadable(profilesOfTest);
      rejectTypesWithTheSameProperties(containerTypes);
      DatabaseDrivers.requirePresent(containerTypes, DockerContainersManager.class.getClassLoader());
      Map<ContainerType, DockerImageName> chosenImages = new EnumMap<>(ContainerType.class);
      for (ContainerType containerType : containerTypes) {
        chosenImages.put(containerType, chosenImage(containerType, images, profilesOfTest));
      }
      rejectAnotherImageForAContainerInUse(images.keySet(), chosenImages);
      replaceKeptContainers(freshContainers ? containerTypes : typesThatRunAnotherImage(chosenImages));

      List<Runnable> starts = new ArrayList<>();
      chosenImages.forEach((containerType, image) -> Optional.ofNullable(NEW_CONTAINERS.get(containerType))
          .ifPresent(newContainer -> starts.add(() -> init(containerType, newContainer, image))));
      starts.add(() -> initAwsEmulator(chosenImages));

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
  public static boolean keepsContainers(KeepContainers keepContainers) {
    Assert.notNull(keepContainers, "keepContainers must not be null");

    return RunningContainers.holdsKeptContainers() || keepContainers == KeepContainers.YES;
  }

  /**
   * Ends the use of the containers by a test class or test method. They stop, unless they are kept, see {@link #keepsContainers(KeepContainers)}: then they
   * keep running for the next test class, and only the WireMock container is emptied, because its stubs came from the test class that has ended.
   *
   * @param keepContainers the setting as the test class sees it, see {@link LibrarySettings}
   * @throws IllegalStateException when a container could not be stopped, or when the setting is {@code false} although an earlier test class kept its
   *                               containers. The use of the containers has ended all the same
   */
  public static void endUse(KeepContainers keepContainers) {
    Assert.notNull(keepContainers, "keepContainers must not be null");

    lock.lock();
    try {
      boolean contradictsAnEarlierClass = RunningContainers.holdsKeptContainers() && keepContainers == KeepContainers.NO;

      if (!keepsContainers(keepContainers)) {
        WireMockStubManager.forgetMethodStubs();
        RunningContainers.stopAll();
        return;
      }
      try {
        WireMockStubManager.reset();
      } finally {
        // Also when the WireMock container does not answer: the next test class must not find the containers of this one in use
        RunningContainers.endUse(ContainerProperties.namesThatClientsReadLater());
      }
      if (contradictsAnEarlierClass) {
        throw new IllegalStateException(MIXED_SETTINGS);
      }
    } finally {
      lock.unlock();
    }
  }

  /**
   * Fails when Spring sees another image than the one a container runs. The library reads only {@code application.yaml} and the files of the profiles it can
   * know; without this check a test could run another version than its configuration says.
   *
   * @param typesWithAnImage the types whose image an annotation names, which wins over the configuration
   * @throws IllegalStateException with the places where the setting can be
   */
  public static void rejectOtherImagesOf(Environment environment, Set<ContainerType> containerTypes, Set<ContainerType> typesWithAnImage) {
    Assert.notNull(environment, "environment must not be null");
    Assert.notNull(containerTypes, CONTAINER_TYPES_REQUIRED);
    Assert.notNull(typesWithAnImage, "typesWithAnImage must not be null");

    for (ContainerType containerType : containerTypes) {
      ContainerImage image = ContainerImage.of(containerType);
      DockerImageName startedImage = startedImages.get(image);
      ImageSettings.imageOfApplication(image, environment)
          .filter(imageOfApplication -> !typesWithAnImage.contains(containerType) && !imageOfApplication.equals(startedImage))
          .ifPresent(imageOfApplication -> {
            throw new IllegalStateException(IMAGE_FOUND_TOO_LATE.formatted(ImageSettings.nameOf(image), imageOfApplication, startedImage));
          });
    }
  }

  /**
   * The image that an annotation names, otherwise the one of the project or the library.
   */
  private static DockerImageName chosenImage(ContainerType containerType, Map<ContainerType, ImageName> images, List<ProfileName> profilesOfTest) {
    ContainerImage image = ContainerImage.of(containerType);
    return images.containsKey(containerType) ? ImageSettings.imageOfAnnotation(image, images.get(containerType)) : ImageSettings.imageOf(image, profilesOfTest);
  }

  private static void init(ContainerType containerType, Function<DockerImageName, GenericContainer<?>> newContainer, DockerImageName image) {
    if (ContainerRegistry.isEnabled(containerType)) {
      return;
    }

    // A kept container has the address that a reused Spring context was built with, so it must be this one and not a new one
    GenericContainer<?> container = RunningContainers.findRunning(containerType).orElseGet(() -> {
      startedImages.put(ContainerImage.of(containerType), image);
      return ContainerStarter.start(containerType, newContainer.apply(image));
    });
    register(containerType, container);
  }

  // Nothing closes the container here: it has to outlive this method and stops when its test class ends, or when the JVM exits
  @SuppressWarnings("resource")
  private static void initAwsEmulator(Map<ContainerType, DockerImageName> chosenImages) {
    List<Map.Entry<ContainerType, DockerImageName>> awsServices = chosenImages.entrySet().stream()
        .filter(chosen -> chosen.getKey().isAwsService() && !ContainerRegistry.isEnabled(chosen.getKey()))
        .toList();
    if (awsServices.isEmpty()) {
      return;
    }

    // Every AWS service has the same image, the one of the emulator
    AwsEmulatorContainer container = runningOrNewAwsEmulator(awsServices.get(0).getKey(), awsServices.get(0).getValue());
    awsServices.forEach(awsService -> register(awsService.getKey(), container));
  }

  /**
   * Whether the test class uses a container of that image. The AWS services share one, so it can be in use for another service than the one a class adds.
   */
  private static boolean isInUse(ContainerImage image) {
    return Arrays.stream(ContainerType.values()).filter(containerType -> ContainerImage.of(containerType) == image).anyMatch(ContainerRegistry::isEnabled);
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
  private static AwsEmulatorContainer runningOrNewAwsEmulator(ContainerType containerType, DockerImageName image) {
    return Arrays.stream(ContainerType.values())
        .filter(ContainerType::isAwsService)
        .flatMap(awsService -> RunningContainers.findRunning(awsService).stream())
        .filter(AwsEmulatorContainer.class::isInstance)
        .map(AwsEmulatorContainer.class::cast)
        .findFirst()
        .orElseGet(() -> {
          startedImages.put(ContainerImage.AWS_EMULATOR, image);
          return ContainerStarter.start(containerType, CommonTestContainers.awsEmulator(image));
        });
  }

  private static void register(ContainerType containerType, GenericContainer<?> container) {
    RunningContainers.register(containerType, container);
    SystemPropertyRegistry.set(ContainerProperties.of(containerType));
  }

  /**
   * A {@code @Nested} class uses the container of the class around it, which cannot change its image while it runs.
   */
  private static void rejectAnotherImageForAContainerInUse(Set<ContainerType> typesWithAnImage, Map<ContainerType, DockerImageName> chosenImages) {
    for (ContainerType containerType : typesThatRunAnotherImage(chosenImages)) {
      if (typesWithAnImage.contains(containerType) && isInUse(ContainerImage.of(containerType))) {
        throw new IllegalStateException(
            IMAGE_OF_A_CONTAINER_IN_USE.formatted(containerType, startedImages.get(ContainerImage.of(containerType)), chosenImages.get(containerType)));
      }
    }
  }

  private static void rejectTypesWithTheSameProperties(Set<ContainerType> containerTypes) {
    for (Set<ContainerType> types : TYPES_WITH_THE_SAME_PROPERTIES) {
      List<String> together = types.stream()
          .filter(type -> containerTypes.contains(type) || ContainerRegistry.isEnabled(type))
          .map(ContainerType::name)
          .toList();
      if (together.size() > 1) {
        throw new IllegalStateException(
            "%s are configured through the same Spring properties, so only one of them can run at a time".formatted(String.join(" and ", together)));
      }
    }
  }

  /**
   * The types whose container was started with another image than the chosen one. It can be in use, kept or stopped by now.
   */
  private static Set<ContainerType> typesThatRunAnotherImage(Map<ContainerType, DockerImageName> chosenImages) {
    Set<ContainerType> types = EnumSet.noneOf(ContainerType.class);
    chosenImages.forEach((containerType, image) -> {
      DockerImageName startedImage = startedImages.get(ContainerImage.of(containerType));
      if (startedImage != null && !startedImage.equals(image)) {
        types.add(containerType);
      }
    });
    return types;
  }
}
