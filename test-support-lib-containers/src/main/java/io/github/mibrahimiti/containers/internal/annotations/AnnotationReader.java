package io.github.mibrahimiti.containers.internal.annotations;

import java.lang.reflect.AnnotatedElement;
import java.util.List;
import java.util.Set;

import io.github.mibrahimiti.containers.annotations.http.WireMockStub;

/**
 * Finds the annotations of the library on a test class or test method: directly, inside another annotation, on a superclass or an interface, and on the
 * method that a test method overrides.
 */
public interface AnnotationReader {
  /**
   * Whether the class or method asks for fresh containers.
   */
  boolean asksForFreshContainers(AnnotatedElement testClassOrMethod);

  /**
   * The enabling annotations at the nearest place that has one: the class or method itself, otherwise the nearest interface, superclass or overridden method.
   * The ones on the class or method itself come before the ones inside another annotation.
   */
  List<EnablingAnnotation> nearestEnablingAnnotationsOf(AnnotatedElement testClassOrMethod);

  /**
   * The stubs of every place, the ones furthest away first. Two that are equal count once.
   */
  Set<WireMockStub> stubsOf(AnnotatedElement testClassOrMethod);
}
