package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnablePostgresOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableRedisOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableS3OnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.EnabledContainers;

/**
 * Enabling annotations next to each other count together, the nearest class in a hierarchy decides, and a {@code @Nested} class sees the classes around it.
 */
class EnabledContainersTest {
  @Test
  void shouldAddAShortcutAnnotationToADirectAnnotation() {
    assertEquals(EnumSet.of(ContainerType.POSTGRES, ContainerType.WIREMOCK), EnabledContainers.typesOf(DirectAndShortcut.class));

    List<WireMockConfig> wireMockConfigs = EnabledContainers.wireMockConfigsOf(DirectAndShortcut.class);
    assertEquals(1, wireMockConfigs.size());
    assertEquals("/api/direct", wireMockConfigs.get(0).path());
  }

  @Test
  void shouldAskForFreshContainersOnlyWithTheAnnotation() throws NoSuchMethodException {
    assertTrue(EnabledContainers.asksForFreshContainers(Fresh.class));
    assertTrue(EnabledContainers.asksForFreshContainers(InheritsFresh.class));
    assertTrue(EnabledContainers.asksForFreshContainers(Fresh.class.getDeclaredMethod("methodWithFreshContainers")));
    assertFalse(EnabledContainers.asksForFreshContainers(TwoShortcuts.class));
    assertFalse(EnabledContainers.asksForFreshContainers(NoAnnotation.class.getDeclaredMethod("methodWithTwoShortcuts")));
  }

  @Test
  void shouldCollectTheTypesOfTwoShortcutAnnotationsOnAClass() {
    assertTrue(EnabledContainers.isPresent(TwoShortcuts.class));
    assertEquals(EnumSet.of(ContainerType.POSTGRES, ContainerType.WIREMOCK), EnabledContainers.typesOf(TwoShortcuts.class));
  }

  @Test
  void shouldCollectTheTypesOfTwoShortcutAnnotationsOnAMethod() throws NoSuchMethodException {
    Method method = NoAnnotation.class.getDeclaredMethod("methodWithTwoShortcuts");

    assertTrue(EnabledContainers.isPresent(method));
    assertEquals(EnumSet.of(ContainerType.S3, ContainerType.WIREMOCK), EnabledContainers.typesOf(method));
  }

  @Test
  void shouldFindNothingWithoutAnnotation() throws NoSuchMethodException {
    assertFalse(EnabledContainers.isPresent(NoAnnotation.class));
    assertFalse(EnabledContainers.isPresent(NoAnnotation.class.getDeclaredMethod("methodWithoutAnnotation")));
    assertTrue(EnabledContainers.typesOf(NoAnnotation.class).isEmpty());
    assertTrue(EnabledContainers.wireMockConfigsOf(NoAnnotation.class).isEmpty());
  }

  @Test
  void shouldInheritTheContainersOfASuperclass() {
    assertEquals(EnumSet.of(ContainerType.POSTGRES, ContainerType.WIREMOCK), EnabledContainers.typesOf(InheritsTwoShortcuts.class));
  }

  @Test
  void shouldLetASubclassReplaceTheContainersOfItsSuperclass() {
    assertEquals(EnumSet.of(ContainerType.REDIS), EnabledContainers.typesOf(ReplacesTwoShortcuts.class));
  }

  @Test
  void shouldNotLookAroundAClassThatIsNotNested() {
    assertFalse(EnabledContainers.isPresentOnEnclosingClass(TwoShortcuts.class));
    assertFalse(EnabledContainers.isPresentOnEnclosingClass(TwoShortcuts.StaticMember.class));
    assertTrue(EnabledContainers.typesOfClassAndEnclosingClasses(TwoShortcuts.StaticMember.class).isEmpty());
  }

  @Test
  void shouldSeeTheContainersOfTheClassesAroundANestedClass() {
    assertFalse(EnabledContainers.isPresent(TwoShortcuts.NestedWithout.class));
    assertTrue(EnabledContainers.isPresentOnEnclosingClass(TwoShortcuts.NestedWithout.class));
    assertEquals(EnumSet.of(ContainerType.POSTGRES, ContainerType.WIREMOCK),
        EnabledContainers.typesOfClassAndEnclosingClasses(TwoShortcuts.NestedWithout.class));

    assertTrue(EnabledContainers.isPresentOnEnclosingClass(TwoShortcuts.NestedWithS3.Deeper.class));
    assertEquals(EnumSet.of(ContainerType.POSTGRES, ContainerType.S3, ContainerType.WIREMOCK),
        EnabledContainers.typesOfClassAndEnclosingClasses(TwoShortcuts.NestedWithS3.Deeper.class));
  }

  static class NoAnnotation {
    @EnableS3OnlyTest
    @EnableWireMockOnlyTest
    void methodWithTwoShortcuts() {
    }

    void methodWithoutAnnotation() {
    }
  }

  @EnablePostgresOnlyTest
  @EnableWireMockOnlyTest
  static class TwoShortcuts {
    static class StaticMember {
    }

    @Nested
    class NestedWithout {
    }

    @Nested
    @EnableS3OnlyTest
    class NestedWithS3 {
      @Nested
      class Deeper {
      }
    }
  }

  static class InheritsTwoShortcuts extends TwoShortcuts {
  }

  @EnableRedisOnlyTest
  static class ReplacesTwoShortcuts extends TwoShortcuts {
  }

  @EnablePostgresOnlyTest
  @FreshContainers
  static class Fresh {
    @EnableS3OnlyTest
    @FreshContainers
    void methodWithFreshContainers() {
    }
  }

  static class InheritsFresh extends Fresh {
  }

  @EnableTestContainers(value = {ContainerType.WIREMOCK}, wireMockConfig = @WireMockConfig(path = "/api/direct"))
  @EnablePostgresOnlyTest
  static class DirectAndShortcut {
  }
}
