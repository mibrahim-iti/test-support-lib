package io.github.mibrahimiti.containers.internal.annotations;

import java.lang.reflect.AnnotatedElement;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Lets Spring read the annotations. Nothing may load this class in a project without {@code spring-core}.
 */
final class SpringAnnotationReader implements AnnotationReader {
  private static final String TEST_CLASS_OR_METHOD_REQUIRED = "testClassOrMethod must not be null";

  private static EnablingAnnotation enablingAnnotationOf(MergedAnnotation<EnableTestContainers> enabling) {
    return new EnablingAnnotation(List.of(enabling.synthesize().value()), imageOf(enabling));
  }

  private static String imageOf(MergedAnnotation<EnableTestContainers> enabling) {
    return Optional.<MergedAnnotation<?>>ofNullable(enabling.getMetaSource())
        .filter(shortcut -> EnablingAnnotation.isShortcut(shortcut.getType()))
        .flatMap(shortcut -> shortcut.getValue(EnablingAnnotation.IMAGE, String.class))
        .orElse("");
  }

  @Override
  public boolean asksForFreshContainers(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    return AnnotatedElementUtils.hasAnnotation(testClassOrMethod, FreshContainers.class);
  }

  @Override
  public List<EnablingAnnotation> nearestEnablingAnnotationsOf(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    MergedAnnotations annotations = MergedAnnotations.from(testClassOrMethod, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY);
    int nearest = annotations.stream(EnableTestContainers.class).mapToInt(MergedAnnotation::getAggregateIndex).min().orElse(0);

    return annotations.stream(EnableTestContainers.class)
        .filter(annotation -> annotation.getAggregateIndex() == nearest)
        .map(SpringAnnotationReader::enablingAnnotationOf)
        .toList();
  }

  @Override
  public Set<WireMockStub> stubsOf(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, TEST_CLASS_OR_METHOD_REQUIRED);

    return AnnotatedElementUtils.findMergedRepeatableAnnotations(testClassOrMethod, WireMockStub.class);
  }
}
