package io.github.mibrahimiti.containers.internal.services;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.WireMockConfig;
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
      types.addAll(ContainerType.setOf(annotation.value()));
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
   * The stubs declared through {@link EnableTestContainers#wireMockConfig()} on the class or method.
   */
  public static List<WireMockConfig> wireMockConfigsOf(AnnotatedElement testClassOrMethod) {
    List<WireMockConfig> wireMockConfigs = new ArrayList<>();
    for (EnableTestContainers annotation : annotationsOf(testClassOrMethod)) {
      wireMockConfigs.addAll(Arrays.asList(annotation.wireMockConfig()));
    }
    return wireMockConfigs;
  }

  /**
   * Every enabling annotation at the nearest place that has one: the class or method itself, otherwise the nearest superclass, interface or overridden method.
   * An annotation further away is not added, so a subclass that declares its own containers replaces the ones of its superclass.
   */
  private static List<EnableTestContainers> annotationsOf(AnnotatedElement testClassOrMethod) {
    List<MergedAnnotation<EnableTestContainers>> annotations = MergedAnnotations.from(testClassOrMethod, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY)
        .stream(EnableTestContainers.class)
        .toList();
    int nearest = annotations.stream().mapToInt(MergedAnnotation::getAggregateIndex).min().orElse(0);

    return annotations.stream().filter(annotation -> annotation.getAggregateIndex() == nearest).map(MergedAnnotation::synthesize).toList();
  }

  private static @Nullable Class<?> enclosingClassOfNested(Class<?> testClass) {
    return testClass.isAnnotationPresent(Nested.class) ? testClass.getEnclosingClass() : null;
  }
}
