package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ContextCustomizer;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.customizers.TestContainersContextCustomizerFactory;

/**
 * Spring caches application contexts by a key that includes the customizers, so equal customizers mean a shared context.
 */
class TestContainersContextCustomizerFactoryTest {
  private static ContextCustomizer customizerFor(Class<?> testClass) {
    return new TestContainersContextCustomizerFactory().createContextCustomizer(testClass, List.of());
  }

  @Test
  void shouldCompareCustomizerWithItselfAndWithOtherObjects() {
    ContextCustomizer customizer = customizerFor(PostgresOnly.class);

    assertEquals(customizer, customizer);
    assertNotEquals(customizer, new Object());
  }

  @Test
  void shouldCreateDifferentCustomizersForDifferentContainerTypes() {
    assertNotEquals(customizerFor(PostgresAndSqs.class), customizerFor(PostgresOnly.class));
  }

  @Test
  void shouldCreateDifferentCustomizersForDifferentImages() {
    ContextCustomizer customizer = customizerFor(OlderPostgres.class);

    assertNotEquals(customizer, customizerFor(PostgresOnly.class));
    assertEquals(customizer, customizerFor(OlderPostgres.NestedWithout.class));
  }

  @Test
  void shouldCreateEqualCustomizersForSameContainerTypes() {
    ContextCustomizer customizer = customizerFor(PostgresAndSqs.class);
    ContextCustomizer sameTypesInOtherOrder = customizerFor(SqsAndPostgres.class);

    assertNotNull(customizer);
    assertEquals(customizer, sameTypesInOtherOrder);
    assertEquals(customizer.hashCode(), sameTypesInOtherOrder.hashCode());
  }

  @Test
  void shouldCreateNoCustomizerWithoutAnnotation() {
    assertNull(customizerFor(NoContainers.class));
  }

  @Test
  void shouldTreatComposedAnnotationLikeDirectAnnotation() {
    assertEquals(customizerFor(PostgresOnly.class), customizerFor(ComposedPostgresOnly.class));
  }

  static class NoContainers {
  }

  @EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS})
  static class PostgresAndSqs {
  }

  @EnableTestContainers({ContainerType.SQS, ContainerType.POSTGRES})
  static class SqsAndPostgres {
  }

  @EnableTestContainers({ContainerType.POSTGRES})
  static class PostgresOnly {
  }

  @EnablePostgres
  static class ComposedPostgresOnly {
  }

  @EnablePostgres(image = "postgres:15.10-alpine")
  static class OlderPostgres {
    @Nested
    class NestedWithout {
    }
  }
}
