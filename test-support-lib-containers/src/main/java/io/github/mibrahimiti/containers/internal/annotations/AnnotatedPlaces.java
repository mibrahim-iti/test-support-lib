package io.github.mibrahimiti.containers.internal.annotations;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Where an annotation can be that counts for a test class or test method.
 */
final class AnnotatedPlaces {
  private AnnotatedPlaces() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The class or method itself, then its interfaces and superclasses, or the methods there that it overrides. The nearest one comes first: the interfaces of a
   * class with everything above them, then its superclass.
   */
  static List<AnnotatedElement> of(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, "testClassOrMethod must not be null");

    List<AnnotatedElement> places = new ArrayList<>(List.of(testClassOrMethod));
    if (testClassOrMethod instanceof Class<?> testClass) {
      places.addAll(typesAbove(testClass));
    } else if (testClassOrMethod instanceof Method method) {
      typesAbove(method.getDeclaringClass()).forEach(type -> places.addAll(overriddenIn(type, method)));
    }
    return places;
  }

  private static boolean isOverridden(Method candidate, Method method) {
    return candidate.getName().equals(method.getName())
        && !Modifier.isPrivate(candidate.getModifiers())
        && !candidate.isBridge()
        && candidate.getParameterCount() == method.getParameterCount()
        && IntStream.range(0, method.getParameterCount()).allMatch(position -> takesTheSame(candidate, method, position));
  }

  /**
   * Java gives the methods of a class in no fixed order, so they are sorted.
   */
  private static List<Method> overriddenIn(Class<?> type, Method method) {
    return Arrays.stream(type.getDeclaredMethods())
        .filter(candidate -> isOverridden(candidate, method))
        .sorted(Comparator.comparing(Method::toGenericString))
        .toList();
  }

  /**
   * Whether the parameters have one type. A parameter of a type variable, as in {@code save(T entity)}, stands for the type that the subclass gives it.
   */
  private static boolean takesTheSame(Method candidate, Method method, int position) {
    Class<?> erased = candidate.getParameterTypes()[position];
    Class<?> own = method.getParameterTypes()[position];
    Type declared = candidate.getGenericParameterTypes()[position];

    return erased == own || (!(declared instanceof Class<?>) && erased.isAssignableFrom(own));
  }

  private static List<Class<?>> typesAbove(Class<?> type) {
    List<Class<?>> above = new ArrayList<>(Arrays.asList(type.getInterfaces()));
    if (type.getSuperclass() != null) {
      above.add(type.getSuperclass());
    }

    List<Class<?>> types = new ArrayList<>();
    above.forEach(next -> {
      types.add(next);
      types.addAll(typesAbove(next));
    });
    return types;
  }
}
