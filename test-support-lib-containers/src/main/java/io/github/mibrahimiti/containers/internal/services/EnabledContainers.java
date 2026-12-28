package io.github.mibrahimiti.containers.internal.services;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Nested;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.annotations.AnnotationReaders;
import io.github.mibrahimiti.containers.internal.annotations.EnablingAnnotation;
import io.github.mibrahimiti.containers.internal.model.ImageName;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Reads the enabling annotations of a test class or test method. Several of them can stand next to each other, for example two shortcut annotations: together
 * they count as one {@link EnableTestContainers} that lists the container types of all of them.
 */
public final class EnabledContainers {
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

    return AnnotationReaders.reader().asksForFreshContainers(testClassOrMethod);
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
    annotationsOf(testClassOrMethod).stream().filter(enabling -> !enabling.image().isEmpty()).forEach(enabling -> {
      ImageName image = imageName(enabling.image(), testClassOrMethod);
      enabling.containerTypes().forEach(type -> images.putIfAbsent(type, image));
    });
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
    annotationsOf(testClassOrMethod).forEach(enabling -> types.addAll(enabling.containerTypes()));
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
  private static List<EnablingAnnotation> annotationsOf(AnnotatedElement testClassOrMethod) {
    return AnnotationReaders.reader().nearestEnablingAnnotationsOf(testClassOrMethod);
  }

  private static ImageName imageName(String image, AnnotatedElement testClassOrMethod) {
    try {
      return new ImageName(image.trim());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("The annotation on %s cannot be used. %s".formatted(testClassOrMethod, e.getMessage()), e);
    }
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
