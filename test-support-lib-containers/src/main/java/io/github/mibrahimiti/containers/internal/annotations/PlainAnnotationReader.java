package io.github.mibrahimiti.containers.internal.annotations;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.platform.commons.support.ReflectionSupport;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Reads the annotations without Spring, with the same result: a test compares the two. Only what needs an annotation of Spring, {@code @AliasFor}, is left
 * out.
 */
final class PlainAnnotationReader implements AnnotationReader {
  private static final String TEST_CLASS_OR_METHOD_REQUIRED = "testClassOrMethod must not be null";

  private static EnablingAnnotation enablingAnnotationOf(AnnotationPath path) {
    String image = path.around().filter(around -> EnablingAnnotation.isShortcut(around.annotationType())).map(PlainAnnotationReader::imageOf).orElse("");
    return new EnablingAnnotation(List.of(((EnableTestContainers) path.annotation()).value()), image);
  }

  private static String imageOf(Annotation shortcut) {
    return ReflectionSupport.findMethod(shortcut.annotationType(), EnablingAnnotation.IMAGE)
        .flatMap(image -> Optional.ofNullable(ReflectionSupport.invokeMethod(image, shortcut)))
        .map(String.class::cast)
        .orElse("");
  }

  /**
   * The paths to the annotations of one type, for each place that has any. The nearest place comes first.
   */
  private static List<List<AnnotationPath>> pathsByPlace(AnnotatedElement testClassOrMethod, Class<? extends Annotation> annotationType) {
    return AnnotatedPlaces.of(testClassOrMethod).stream()
        .map(place -> AnnotationPath.of(place).stream().filter(path -> path.annotation().annotationType() == annotationType).toList())
        .filter(paths -> !paths.isEmpty())
        .toList();
  }

  @Override
  public boolean asksForFreshContainers(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    return !pathsByPlace(testClassOrMethod, FreshContainers.class).isEmpty();
  }

  @Override
  public List<EnablingAnnotation> nearestEnablingAnnotationsOf(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    return pathsByPlace(testClassOrMethod, EnableTestContainers.class).stream()
        .limit(1)
        .flatMap(Collection::stream)
        .map(PlainAnnotationReader::enablingAnnotationOf)
        .toList();
  }

  @Override
  public Set<WireMockStub> stubsOf(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    List<List<AnnotationPath>> furthestFirst = new ArrayList<>(pathsByPlace(testClassOrMethod, WireMockStub.class));
    Collections.reverse(furthestFirst);

    Set<WireMockStub> stubs = new LinkedHashSet<>();
    furthestFirst.stream().flatMap(Collection::stream).map(AnnotationPath::annotation).map(WireMockStub.class::cast).forEach(stubs::add);
    return stubs;
  }
}
