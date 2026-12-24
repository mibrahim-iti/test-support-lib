package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.aws.EnableS3;
import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;
import io.github.mibrahimiti.containers.annotations.database.EnableMySql;
import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.model.ImageName;
import io.github.mibrahimiti.containers.internal.services.EnabledContainers;

/**
 * Enabling annotations next to each other count together, the nearest class in a hierarchy decides, and a {@code @Nested} class sees the classes around it.
 */
class EnabledContainersTest {
  @Test
  void shouldAddAShortcutAnnotationToADirectAnnotation() {
    assertEquals(EnumSet.of(ContainerType.POSTGRES, ContainerType.WIREMOCK), EnabledContainers.typesOf(DirectAndShortcut.class));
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
  void shouldFindNoClassAroundATopLevelClassThatIsMarkedAsNested() {
    assertTrue(EnabledContainers.enclosingClassesOfNested(NestedByMistake.class).isEmpty());
    assertFalse(EnabledContainers.isPresentOnEnclosingClass(NestedByMistake.class));
    assertEquals(EnumSet.of(ContainerType.POSTGRES), EnabledContainers.typesOfClassAndEnclosingClasses(NestedByMistake.class));
  }

  @Test
  void shouldFindNothingWithoutAnnotation() throws NoSuchMethodException {
    assertFalse(EnabledContainers.isPresent(NoAnnotation.class));
    assertFalse(EnabledContainers.isPresent(NoAnnotation.class.getDeclaredMethod("methodWithoutAnnotation")));
    assertTrue(EnabledContainers.typesOf(NoAnnotation.class).isEmpty());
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

  @Test
  void shouldFindTheImageOfTheNearestAnnotation() {
    assertEquals(Map.of(ContainerType.POSTGRES, new ImageName("postgres:15.10-alpine")), EnabledContainers.imagesOf(OlderPostgres.class));
    assertEquals(Map.of(ContainerType.POSTGRES, new ImageName("postgres:15.10-alpine")), EnabledContainers.imagesOf(InheritsOlderPostgres.class));
    assertEquals(Map.of(ContainerType.POSTGRES, new ImageName("postgres:15.10-alpine")), EnabledContainers.imagesOf(TeamAnnotation.class));
    assertEquals(Map.of(ContainerType.POSTGRES, new ImageName("postgres:17.5-alpine")), EnabledContainers.imagesOf(TeamAnnotationAndOwnImage.class));
    assertEquals(Map.of(ContainerType.MYSQL, new ImageName("mysql:8.4.13")), EnabledContainers.imagesOf(OlderMySql.class));
    assertEquals(Map.of(), EnabledContainers.imagesOf(TwoShortcuts.class));
    assertEquals(Map.of(), EnabledContainers.imagesOf(ReplacesOlderPostgres.class));
    assertEquals(Map.of(), EnabledContainers.imagesOf(ReplacesOlderPostgresByTheUsualOne.class));
  }

  @Test
  void shouldRejectAnImageWithoutAVersion() {
    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> EnabledContainers.imagesOf(PostgresWithoutVersion.class));

    assertTrue(failure.getMessage().contains(PostgresWithoutVersion.class.getName()), failure.getMessage());
  }

  static class NoAnnotation {
    @EnableS3
    @EnableWireMock
    void methodWithTwoShortcuts() {
    }

    void methodWithoutAnnotation() {
    }
  }

  @EnablePostgres
  @EnableWireMock
  static class TwoShortcuts {
    static class StaticMember {
    }

    @Nested
    class NestedWithout {
    }

    @Nested
    @EnableS3
    class NestedWithS3 {
      @Nested
      class Deeper {
      }
    }
  }

  static class InheritsTwoShortcuts extends TwoShortcuts {
  }

  @EnableRedis
  static class ReplacesTwoShortcuts extends TwoShortcuts {
  }

  @EnablePostgres
  @FreshContainers
  static class Fresh {
    @EnableS3
    @FreshContainers
    void methodWithFreshContainers() {
    }
  }

  static class InheritsFresh extends Fresh {
  }

  @EnableMySql(image = "mysql:8.4.13")
  static class OlderMySql {
  }

  @EnablePostgres(image = "postgres:15.10-alpine")
  static class OlderPostgres {
  }

  @EnablePostgres(image = "postgres")
  static class PostgresWithoutVersion {
  }

  static class InheritsOlderPostgres extends OlderPostgres {
  }

  @EnableRedis
  static class ReplacesOlderPostgres extends OlderPostgres {
  }

  @EnableTestContainers({ContainerType.POSTGRES})
  static class ReplacesOlderPostgresByTheUsualOne extends OlderPostgres {
  }

  @EnablePostgres(image = "postgres:15.10-alpine")
  @Retention(RetentionPolicy.RUNTIME)
  @interface EnableContainersOfTheTeam {
  }

  @EnableContainersOfTheTeam
  static class TeamAnnotation {
  }

  @EnableContainersOfTheTeam
  @EnablePostgres(image = "postgres:17.5-alpine")
  static class TeamAnnotationAndOwnImage {
  }

  @EnableTestContainers({ContainerType.WIREMOCK})
  @EnablePostgres
  static class DirectAndShortcut {
  }
}

@Nested
@EnablePostgres
class NestedByMistake {
}
