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
import org.springframework.core.annotation.AliasFor;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.aws.EnableKms;
import io.github.mibrahimiti.containers.annotations.aws.EnableS3;
import io.github.mibrahimiti.containers.annotations.aws.EnableSqs;
import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;
import io.github.mibrahimiti.containers.annotations.database.EnableMySql;
import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.messaging.EnableArtemis;
import io.github.mibrahimiti.containers.annotations.messaging.EnableKafkaContainer;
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
  void shouldFindTheImageOfEveryShortcutAnnotation() {
    Map<ContainerType, ImageName> images = Map.of(ContainerType.ARTEMIS, new ImageName("apache/artemis:2.57.0"), ContainerType.KAFKA,
        new ImageName("apache/kafka:4.3.2"), ContainerType.REDIS, new ImageName("redis:7.4.1"), ContainerType.WIREMOCK,
        new ImageName("wiremock/wiremock:3.13.2"));

    assertEquals(images, EnabledContainers.imagesOf(ManyImages.class));
  }

  @Test
  void shouldFindTheImageThatAnAnnotationOfTheProjectHandsOn() {
    assertEquals(Map.of(ContainerType.REDIS, new ImageName("redis:7.4.1")), EnabledContainers.imagesOf(RedisOfTheTeam.class));
    assertEquals(Map.of(ContainerType.REDIS, new ImageName("redis:8.0.2")), EnabledContainers.imagesOf(NewerRedisOfTheTeam.class));
  }

  @Test
  void shouldIgnoreAnImageThatIsNotOneOfTheLibrary() {
    assertEquals(EnumSet.of(ContainerType.REDIS), EnabledContainers.typesOf(AnnotationWithAPicture.class));
    assertEquals(Map.of(), EnabledContainers.imagesOf(AnnotationWithAPicture.class));
  }

  @Test
  void shouldRejectTwoImagesForTheOneEmulator() {
    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> EnabledContainers.imagesOf(TwoEmulators.class));
    assertTrue(failure.getMessage().contains("floci/floci:2.4.0"), failure.getMessage());
    assertTrue(failure.getMessage().contains("floci/floci:2.7.0"), failure.getMessage());

    assertThrowsExactly(IllegalStateException.class, () -> EnabledContainers.imagesOfClassAndEnclosingClasses(OlderEmulator.NestedWithNewer.class));
  }

  @Test
  void shouldUseTheImageOfOneAwsServiceForAllOfThem() {
    ImageName emulator = new ImageName("floci/floci:2.4.0");

    assertEquals(Map.of(ContainerType.S3, emulator, ContainerType.SQS, emulator), EnabledContainers.imagesOf(OlderEmulator.class));
    assertEquals(Map.of(ContainerType.KMS, emulator, ContainerType.S3, emulator, ContainerType.SQS, emulator),
        EnabledContainers.imagesOfClassAndEnclosingClasses(OlderEmulator.NestedWithout.class));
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

  @EnableArtemis(image = "apache/artemis:2.57.0")
  @EnableKafkaContainer(image = "apache/kafka:4.3.2")
  @EnablePostgres
  @EnableRedis(image = "redis:7.4.1")
  @EnableWireMock(image = "wiremock/wiremock:3.13.2")
  static class ManyImages {
  }

  @EnableS3
  @EnableSqs(image = "floci/floci:2.4.0")
  static class OlderEmulator {
    @Nested
    @EnableKms
    class NestedWithout {
    }

    @Nested
    @EnableKms(image = "floci/floci:2.7.0")
    class NestedWithNewer {
    }
  }

  @EnableS3(image = "floci/floci:2.7.0")
  @EnableSqs(image = "floci/floci:2.4.0")
  static class TwoEmulators {
  }

  @EnableTestContainers({ContainerType.REDIS})
  @Retention(RetentionPolicy.RUNTIME)
  @interface EnableRedisWithAPicture {
    String image();
  }

  @EnableRedisWithAPicture(image = "logo.png")
  static class AnnotationWithAPicture {
  }

  @EnableRedis
  @Retention(RetentionPolicy.RUNTIME)
  @interface EnableRedisOfTheTeam {
    @AliasFor(annotation = EnableRedis.class, attribute = "image")
    String version() default "redis:7.4.1";
  }

  @EnableRedisOfTheTeam
  static class RedisOfTheTeam {
  }

  @EnableRedisOfTheTeam(version = "redis:8.0.2")
  static class NewerRedisOfTheTeam {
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
