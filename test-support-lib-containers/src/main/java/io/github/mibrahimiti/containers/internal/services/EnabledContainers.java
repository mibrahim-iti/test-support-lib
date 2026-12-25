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
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.util.Assert;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.model.ImageName;

/**
 * Reads the enabling annotations of a test class or test method. Several of them can stand next to each other, for example two shortcut annotations: together
 * they count as one {@link EnableTestContainers} that lists the container types of all of them.
 */
public final class EnabledContainers {
  // Every shortcut annotation has it. What an annotation of the project around @EnableTestContainers calls image can be something else
  private static final String IMAGE = "image";
  private static final String PACKAGE_OF_THE_ANNOTATIONS = EnableTestContainers.class.getPackageName();
  private static final String TEST_CLASS_OR_METHOD_REQUIRED = "testClassOrMethod must not be null";
  private static final String TEST_CLASS_REQUIRED = "testClass must not be null";

  private EnabledContainers() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Whether the class or method carries {@link FreshContainers}, directly, through a composed annotation or through a superclass.
   */
  public static boolean asksForFreshContainers(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    return AnnotatedElementUtils.hasAnnotation(testClassOrMethod, FreshContainers.class);
  }

  /**
   * The classes around a {@code @Nested} class, the nearest one first. For any other class the list is empty, also when it is a member of another class.
   */
  public static List<Class<?>> enclosingClassesOfNested(Class<?> testClass) {
    Assert.notNull(testClass, TEST_CLASS_REQUIRED);

    List<Class<?>> enclosingClasses = new ArrayList<>();
    Class<?> current = testClass;
    // A class can carry @Nested by mistake and have no class around it. JUnit runs it all the same
    while (current.isAnnotationPresent(Nested.class) && current.getEnclosingClass() != null) {
      current = current.getEnclosingClass();
      enclosingClasses.add(current);
    }
    return enclosingClasses;
  }

  /**
   * The images that the enabling annotations of the class or method name themselves, as in {@code @EnablePostgres(image = "postgres:15.10-alpine")}. A type
   * without an image is left out. The image of one AWS service counts for all of them, because one emulator serves them.
   *
   * @throws IllegalStateException when an image has no version, or when two AWS services name different images
   */
  public static Map<ContainerType, ImageName> imagesOf(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    Map<ContainerType, ImageName> images = new EnumMap<>(ContainerType.class);
    // An annotation on the class itself comes before the same one inside an annotation of the project, so it can name another image
    nearestOf(testClassOrMethod).forEach(enabling -> imageOf(enabling).map(image -> imageName(image, testClassOrMethod))
        .ifPresent(image -> Arrays.stream(enabling.synthesize().value()).forEach(type -> images.putIfAbsent(type, image))));
    shareTheImageOfTheEmulator(images, typesOf(testClassOrMethod), testClassOrMethod);
    return images;
  }

  /**
   * The images named for the containers that run while the given class runs. For a {@code @Nested} class its own come first, then the ones of the classes
   * around it.
   *
   * @throws IllegalStateException when an image has no version, or when two AWS services name different images
   */
  public static Map<ContainerType, ImageName> imagesOfClassAndEnclosingClasses(Class<?> testClass) {
    Assert.notNull(testClass, TEST_CLASS_REQUIRED);

    Map<ContainerType, ImageName> images = imagesOf(testClass);
    enclosingClassesOfNested(testClass).forEach(enclosing -> imagesOf(enclosing).forEach(images::putIfAbsent));
    shareTheImageOfTheEmulator(images, typesOfClassAndEnclosingClasses(testClass), testClass);
    return images;
  }

  /**
   * Whether the class or method carries an enabling annotation, directly, through a shortcut annotation or through a superclass.
   */
  public static boolean isPresent(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    return !annotationsOf(testClassOrMethod).isEmpty();
  }

  /**
   * Whether a class around the given {@code @Nested} class carries an enabling annotation. Such a class starts the containers before the nested class runs and
   * stops them after it.
   */
  public static boolean isPresentOnEnclosingClass(Class<?> testClass) {
    Assert.notNull(testClass, TEST_CLASS_REQUIRED);

    return enclosingClassesOfNested(testClass).stream().anyMatch(EnabledContainers::isPresent);
  }

  /**
   * The container types that the class or method asks for. Without an enabling annotation the set is empty.
   */
  public static Set<ContainerType> typesOf(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    Set<ContainerType> types = EnumSet.noneOf(ContainerType.class);
    for (EnableTestContainers annotation : annotationsOf(testClassOrMethod)) {
      types.addAll(Arrays.asList(annotation.value()));
    }
    return types;
  }

  /**
   * The container types that run while the given class runs: its own and, for a {@code @Nested} class, the ones of the classes around it.
   */
  public static Set<ContainerType> typesOfClassAndEnclosingClasses(Class<?> testClass) {
    Assert.notNull(testClass, TEST_CLASS_REQUIRED);

    Set<ContainerType> types = typesOf(testClass);
    enclosingClassesOfNested(testClass).forEach(enclosing -> types.addAll(typesOf(enclosing)));
    return types;
  }

  /**
   * Every enabling annotation at the nearest place that has one: the class or method itself, otherwise the nearest superclass, interface or overridden method.
   * An annotation further away is not added, so a subclass that declares its own containers replaces the ones of its superclass.
   */
  private static List<EnableTestContainers> annotationsOf(AnnotatedElement testClassOrMethod) {
    return nearestOf(testClassOrMethod).map(MergedAnnotation::synthesize).toList();
  }

  private static ImageName imageName(String image, AnnotatedElement testClassOrMethod) {
    try {
      return new ImageName(image.trim());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("The annotation on %s cannot be used. %s".formatted(testClassOrMethod, e.getMessage()), e);
    }
  }

  /**
   * The image that the shortcut annotation around {@code @EnableTestContainers} names, such as {@code @EnableRedis(image = "redis:7.4.1")}. Empty without a
   * shortcut annotation, because {@code @EnableTestContainers} can list several types.
   */
  private static Optional<String> imageOf(MergedAnnotation<EnableTestContainers> enabling) {
    return Optional.<MergedAnnotation<?>>ofNullable(enabling.getMetaSource())
        .filter(shortcut -> shortcut.getType().getPackageName().startsWith(PACKAGE_OF_THE_ANNOTATIONS))
        .flatMap(shortcut -> shortcut.getValue(IMAGE, String.class))
        .filter(image -> !image.isEmpty());
  }

  /**
   * The enabling annotations at the place that {@link #annotationsOf(AnnotatedElement)} describes. The ones on the class or method itself come first.
   */
  private static Stream<MergedAnnotation<EnableTestContainers>> nearestOf(AnnotatedElement testClassOrMethod) {
    MergedAnnotations annotations = MergedAnnotations.from(testClassOrMethod, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY);
    int nearest = annotations.stream(EnableTestContainers.class).mapToInt(MergedAnnotation::getAggregateIndex).min().orElse(0);

    return annotations.stream(EnableTestContainers.class).filter(annotation -> annotation.getAggregateIndex() == nearest);
  }

  private static void shareTheImageOfTheEmulator(Map<ContainerType, ImageName> images, Set<ContainerType> types, AnnotatedElement testClassOrMethod) {
    List<ImageName> emulators = images.entrySet().stream().filter(image -> image.getKey().isAwsService()).map(Map.Entry::getValue).distinct().toList();
    if (emulators.size() > 1) {
      throw new IllegalStateException("One emulator serves every AWS service, so %s cannot ask for %s and %s".formatted(
          testClassOrMethod, emulators.get(0), emulators.get(1)));
    }
    emulators.forEach(emulator -> types.stream().filter(ContainerType::isAwsService).forEach(awsService -> images.put(awsService, emulator)));
  }
}
