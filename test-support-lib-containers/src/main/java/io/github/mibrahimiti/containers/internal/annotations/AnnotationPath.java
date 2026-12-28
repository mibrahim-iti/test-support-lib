package io.github.mibrahimiti.containers.internal.annotations;

import java.lang.annotation.Annotation;
import java.lang.annotation.Repeatable;
import java.lang.reflect.AnnotatedElement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.platform.commons.support.ReflectionSupport;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * An annotation and how it got there. {@code @EnableRedis} on a class has {@code @EnableTestContainers} inside it, so the path to that one has two steps.
 *
 * @param steps the annotation on the class or method first, the one that was found last
 */
record AnnotationPath(List<Annotation> steps) {
  AnnotationPath {
    Assert.notEmpty(steps, "steps must not be empty");
    steps = List.copyOf(steps);
  }

  /**
   * Every annotation of one class or method, with the ones inside them. A shorter path comes first, and paths of one length keep the order of the source.
   */
  static List<AnnotationPath> of(AnnotatedElement place) {
    Assert.notNull(place, "place must not be null");

    List<AnnotationPath> paths = new ArrayList<>();
    declaredOn(place).map(annotation -> new AnnotationPath(List.of(annotation))).forEach(path -> addWithTheOnesInside(path, paths));
    paths.sort(Comparator.comparingInt(path -> path.steps().size()));
    return paths;
  }

  private static void addWithTheOnesInside(AnnotationPath start, List<AnnotationPath> paths) {
    Deque<AnnotationPath> open = new ArrayDeque<>(List.of(start));
    while (!open.isEmpty()) {
      AnnotationPath path = open.remove();
      paths.add(path);
      // An annotation can carry itself, directly or through another one
      declaredOn(path.annotation().annotationType()).filter(inside -> !path.has(inside.annotationType())).map(path::followedBy).forEach(open::add);
    }
  }

  /**
   * The annotations on the class or method. The ones of Java itself, such as {@code @Retention}, say nothing here, and repeated ones are taken out of the
   * annotation that the compiler puts around them.
   */
  private static Stream<Annotation> declaredOn(AnnotatedElement place) {
    return Arrays.stream(place.getDeclaredAnnotations())
        .filter(annotation -> !annotation.annotationType().getPackageName().startsWith("java.lang"))
        .flatMap(AnnotationPath::repeatedOrItself);
  }

  private static boolean isContainerOfRepeated(Class<? extends Annotation> annotationType, Class<?> typeOfValue) {
    return Optional.ofNullable(typeOfValue.getComponentType())
        .map(repeated -> repeated.getAnnotation(Repeatable.class))
        .filter(repeatable -> repeatable.value() == annotationType)
        .isPresent();
  }

  private static Stream<Annotation> repeatedOrItself(Annotation annotation) {
    return ReflectionSupport.findMethod(annotation.annotationType(), "value")
        .filter(value -> isContainerOfRepeated(annotation.annotationType(), value.getReturnType()))
        .flatMap(value -> Optional.ofNullable(ReflectionSupport.invokeMethod(value, annotation)))
        .map(repeated -> Arrays.stream((Annotation[]) repeated))
        .orElseGet(() -> Stream.of(annotation));
  }

  /**
   * The annotation that was found.
   */
  Annotation annotation() {
    return steps.get(steps.size() - 1);
  }

  /**
   * The annotation around the one that was found. Empty when it is on the class or method itself.
   */
  Optional<Annotation> around() {
    return steps.size() == 1 ? Optional.empty() : Optional.of(steps.get(steps.size() - 2));
  }

  private AnnotationPath followedBy(Annotation inside) {
    return new AnnotationPath(Stream.concat(steps.stream(), Stream.of(inside)).toList());
  }

  private boolean has(Class<? extends Annotation> annotationType) {
    return steps.stream().anyMatch(step -> step.annotationType() == annotationType);
  }
}
