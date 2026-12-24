package io.github.mibrahimiti.containers.internal.services;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;

import io.github.mibrahimiti.containers.annotations.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Reads the enabling annotations of a test class or test method. Several of them can stand next to each other, for example two shortcut annotations: together
 * they count as one {@link EnableTestContainers} that lists the container types of all of them.
 */
public final class EnabledContainers {
  private EnabledContainers() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Whether the class or method carries {@link FreshContainers}, directly, through a composed annotation or through a superclass.
   */
  public static boolean asksForFreshContainers(AnnotatedElement testClassOrMethod) {
    return AnnotatedElementUtils.hasAnnotation(testClassOrMethod, FreshContainers.class);
  }

  /**
   * The images that the enabling annotations of the class or method name themselves, as in {@code @EnablePostgres(image = "postgres:15.10-alpine")}. A type
   * without an image is left out.
   */
  public static Map<ContainerType, String> imagesOf(AnnotatedElement testClassOrMethod) {
    Map<ContainerType, String> images = new EnumMap<>(ContainerType.class);
    // An annotation on the class itself comes before the same one inside an annotation of the project, so it can name another image
    nearestOf(EnablePostgres.class, testClassOrMethod)
        .map(EnablePostgres::image)
        .filter(image -> !image.isEmpty())
        .findFirst()
        .ifPresent(image -> images.put(ContainerType.POSTGRES, image));
    return images;
  }

  /**
   * The images named for the containers that run while the given class runs. For a {@code @Nested} class its own come first, then the ones of the classes
   * around it.
   */
  public static Map<ContainerType, String> imagesOfClassAndEnclosingClasses(Class<?> testClass) {
    Map<ContainerType, String> images = imagesOf(testClass);
    for (Class<?> enclosing = enclosingClassOfNested(testClass); enclosing != null; enclosing = enclosingClassOfNested(enclosing)) {
      imagesOf(enclosing).forEach(images::putIfAbsent);
    }
    return images;
  }

  /**
   * Whether the class or method carries an enabling annotation, directly, through a shortcut annotation or through a superclass.
   */
  public static boolean isPresent(AnnotatedElement testClassOrMethod) {
    return !annotationsOf(testClassOrMethod).isEmpty();
  }

  /**
   * Whether a class around the given {@code @Nested} class carries an enabling annotation. Such a class starts the containers before the nested class runs and
   * stops them after it.
   */
  public static boolean isPresentOnEnclosingClass(Class<?> testClass) {
    for (Class<?> enclosing = enclosingClassOfNested(testClass); enclosing != null; enclosing = enclosingClassOfNested(enclosing)) {
      if (isPresent(enclosing)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The container types that the class or method asks for. Without an enabling annotation the set is empty.
   */
  public static Set<ContainerType> typesOf(AnnotatedElement testClassOrMethod) {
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
    Set<ContainerType> types = typesOf(testClass);
    for (Class<?> enclosing = enclosingClassOfNested(testClass); enclosing != null; enclosing = enclosingClassOfNested(enclosing)) {
      types.addAll(typesOf(enclosing));
    }
    return types;
  }

  /**
   * Every enabling annotation at the nearest place that has one: the class or method itself, otherwise the nearest superclass, interface or overridden method.
   * An annotation further away is not added, so a subclass that declares its own containers replaces the ones of its superclass.
   */
  private static List<EnableTestContainers> annotationsOf(AnnotatedElement testClassOrMethod) {
    return nearestOf(EnableTestContainers.class, testClassOrMethod).toList();
  }

  /**
   * The annotations of the given type at the place that {@link #annotationsOf(AnnotatedElement)} describes.
   */
  private static <A extends Annotation> Stream<A> nearestOf(Class<A> annotationType, AnnotatedElement testClassOrMethod) {
    MergedAnnotations annotations = MergedAnnotations.from(testClassOrMethod, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY);
    int nearest = annotations.stream(EnableTestContainers.class).mapToInt(MergedAnnotation::getAggregateIndex).min().orElse(0);

    return annotations.stream(annotationType).filter(annotation -> annotation.getAggregateIndex() == nearest).map(MergedAnnotation::synthesize);
  }

  private static @Nullable Class<?> enclosingClassOfNested(Class<?> testClass) {
    return testClass.isAnnotationPresent(Nested.class) ? testClass.getEnclosingClass() : null;
  }
}
