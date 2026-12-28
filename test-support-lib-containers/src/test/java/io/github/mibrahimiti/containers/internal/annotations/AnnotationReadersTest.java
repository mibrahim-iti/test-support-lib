package io.github.mibrahimiti.containers.internal.annotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Annotation;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.AnnotatedElement;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.aws.EnableS3;
import io.github.mibrahimiti.containers.annotations.aws.EnableSqs;
import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;
import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Spring reads the annotations in a project that has it, and the library reads them itself in one that does not. A test must mean the same in both, so every
 * case here goes through the two readers.
 */
class AnnotationReadersTest {
  private static final AnnotationReader PLAIN = new PlainAnnotationReader();
  private static final AnnotationReader SPRING = new SpringAnnotationReader();

  static Stream<AnnotatedElement> classesAndMethods() {
    List<Class<?>> classes = List.of(Base.class, Carries.class, Cyclic.class, Direct.class, EmptySubclass.class, ImplementsTwo.class,
        InterfaceBeforeSuperclass.class, Many.class, NoAnnotation.class, OwnBeforeInherited.class, OwnBeforeTeam.class, Picture.class, RepeatedByTheTeam.class,
        StubsEverywhere.class, TeamOfTeam.class, TypedBase.class, TypedTest.class);
    return classes.stream().flatMap(type -> Stream.concat(Stream.of(type), Arrays.stream(type.getDeclaredMethods()).filter(method -> !method.isBridge())));
  }

  private static List<String> pathsOf(AnnotationReader reader, AnnotatedElement testClassOrMethod) {
    return reader.stubsOf(testClassOrMethod).stream().map(WireMockStub::path).toList();
  }

  @Test
  void shouldChooseTheReaderByTheClasspath() {
    assertInstanceOf(SpringAnnotationReader.class, AnnotationReaders.reader());
    // The class loader of the JDK knows nothing of Spring
    assertInstanceOf(PlainAnnotationReader.class, AnnotationReaders.of(ClassLoader.getPlatformClassLoader()));
  }

  @Test
  void shouldFindWhatTheCasesAreAbout() throws NoSuchMethodException {
    assertEquals(List.of(new EnablingAnnotation(List.of(ContainerType.S3), "")), PLAIN.nearestEnablingAnnotationsOf(InterfaceBeforeSuperclass.class));
    assertEquals(List.of(
        new EnablingAnnotation(List.of(ContainerType.REDIS), "redis:8.0.2"), new EnablingAnnotation(List.of(ContainerType.REDIS), "redis:7.4.1")),
        PLAIN.nearestEnablingAnnotationsOf(OwnBeforeTeam.class));
    assertEquals(List.of(new EnablingAnnotation(List.of(ContainerType.REDIS), "")), PLAIN.nearestEnablingAnnotationsOf(Picture.class));
    assertEquals(List.of("/base", "/interface", "/first", "/second", "/team"), pathsOf(PLAIN, StubsEverywhere.class));
    assertEquals(List.of("/one", "/two"), pathsOf(PLAIN, RepeatedByTheTeam.class));
    assertEquals(List.of(new EnablingAnnotation(List.of(ContainerType.SQS), "")),
        PLAIN.nearestEnablingAnnotationsOf(TypedTest.class.getDeclaredMethod("save", String.class)));
    assertTrue(PLAIN.nearestEnablingAnnotationsOf(TypedTest.class.getDeclaredMethod("load", String.class)).isEmpty());
    assertTrue(PLAIN.nearestEnablingAnnotationsOf(EmptySubclass.class.getDeclaredMethod("hidden")).isEmpty());
    assertTrue(PLAIN.asksForFreshContainers(EmptySubclass.class));
  }

  @ParameterizedTest
  @MethodSource("classesAndMethods")
  void shouldReadTheSameAsSpring(AnnotatedElement testClassOrMethod) {
    assertEquals(SPRING.nearestEnablingAnnotationsOf(testClassOrMethod), PLAIN.nearestEnablingAnnotationsOf(testClassOrMethod));
    assertEquals(SPRING.asksForFreshContainers(testClassOrMethod), PLAIN.asksForFreshContainers(testClassOrMethod));
    assertEquals(List.copyOf(SPRING.stubsOf(testClassOrMethod)), List.copyOf(PLAIN.stubsOf(testClassOrMethod)));
  }

  @Test
  void shouldRejectAPathWithoutSteps() {
    List<Annotation> noSteps = List.of();

    assertThrowsExactly(IllegalArgumentException.class, () -> new AnnotationPath(noSteps));
  }

  @EnableRedis(image = "redis:7.4.1")
  @FreshContainers
  @Retention(RetentionPolicy.RUNTIME)
  @WireMockStub(path = "/team")
  @interface Team {
  }

  @EnablePostgres(image = "postgres:17.5-alpine")
  @Retention(RetentionPolicy.RUNTIME)
  @Team
  @interface TeamAroundTeam {
  }

  @EnableTestContainers(ContainerType.REDIS)
  @Retention(RetentionPolicy.RUNTIME)
  @interface WithAPicture {
    String image() default "logo.png";
  }

  @CycleB
  @EnableS3
  @Retention(RetentionPolicy.RUNTIME)
  @interface CycleA {
  }

  @CycleA
  @CycleB
  @EnableSqs
  @Retention(RetentionPolicy.RUNTIME)
  @interface CycleB {
  }

  @Repeatable(TwoStubs.class)
  @Retention(RetentionPolicy.RUNTIME)
  @WireMockStub(path = "/one")
  @WireMockStub(path = "/two")
  @interface TwoStub {
    int number();
  }

  @Retention(RetentionPolicy.RUNTIME)
  @interface TwoStubs {
    TwoStub[] value();
  }

  @EnableS3
  @WireMockStub(path = "/interface")
  interface WithS3 {
    @EnableS3
    @WireMockStub(path = "/method-of-the-interface")
    void test();
  }

  @EnableSqs
  interface WithSqs {
    @EnableSqs
    void test();
  }

  interface AboveWithSqs extends WithSqs {
  }

  static class NoAnnotation {
    void test() {
    }
  }

  @EnablePostgres
  @FreshContainers
  @WireMockStub(path = "/base")
  static class Base {
    @EnablePostgres
    private void hidden() {
    }

    @EnablePostgres
    void overloaded(int number) {
    }

    @EnablePostgres(image = "postgres:17.5-alpine")
    @FreshContainers
    @WireMockStub(path = "/base-method")
    public void test() {
    }
  }

  static class EmptySubclass extends Base {
    void hidden() {
    }

    void overloaded(String text) {
    }

    @Override
    public void test() {
    }
  }

  @EnableRedis
  static class OwnBeforeInherited extends Base {
    @EnableRedis
    @Override
    @WireMockStub(path = "/own-method")
    public void test() {
    }
  }

  static class InterfaceBeforeSuperclass extends Base implements WithS3 {
    @Override
    public void test() {
    }
  }

  static class ImplementsTwo implements AboveWithSqs, WithS3 {
    @Override
    public void test() {
    }
  }

  @EnableTestContainers({ContainerType.ARTEMIS, ContainerType.KAFKA})
  static class Direct {
  }

  @Team
  static class Carries {
    @Team
    void test() {
    }
  }

  @TeamAroundTeam
  static class TeamOfTeam {
  }

  @EnableRedis(image = "redis:8.0.2")
  @Team
  static class OwnBeforeTeam {
  }

  @WithAPicture
  static class Picture {
  }

  @CycleA
  static class Cyclic {
  }

  @EnableS3
  @EnableTestContainers(ContainerType.POSTGRES)
  @EnableWireMock(image = "wiremock/wiremock:3.13.2")
  @TeamAroundTeam
  static class Many {
  }

  @Team
  @WireMockStub(path = "/first")
  @WireMockStub(path = "/second")
  static class StubsEverywhere extends Base implements WithS3 {
    @Override
    @WireMockStub(path = "/first")
    @WireMockStub(path = "/base-method")
    public void test() {
    }
  }

  @TwoStub(number = 1)
  @TwoStub(number = 2)
  static class RepeatedByTheTeam {
  }

  abstract static class TypedBase<T> {
    @EnableSqs
    void load(Object key) {
    }

    @EnableSqs
    abstract void save(T entity);
  }

  static class TypedTest extends TypedBase<String> {
    void load(String key) {
    }

    @Override
    void save(String entity) {
    }
  }
}
