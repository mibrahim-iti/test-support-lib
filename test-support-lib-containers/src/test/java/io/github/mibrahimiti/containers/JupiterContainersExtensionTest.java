package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import io.github.mibrahimiti.containers.annotations.EnablePostgresOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Class-level and method-level containers must not be combined, because the cleanup after the method stops all containers. A {@code @Nested} class counts
 * with the class around it. A Spring test class is one that runs with the extension of Spring, whichever annotation brings it.
 */
class JupiterContainersExtensionTest {
  private static ExtensionContext contextFor(Class<?> testClass) {
    ExtensionContext extensionContext = mock(ExtensionContext.class);
    doReturn(testClass).when(extensionContext).getRequiredTestClass();
    return extensionContext;
  }

  @Test
  void shouldAcceptMethodLevelOnly() {
    ExtensionContext extensionContext = contextFor(MethodLevelOnly.class);

    assertDoesNotThrow(() -> new JupiterContainersExtension().beforeAll(extensionContext));
  }

  @ParameterizedTest
  @ValueSource(classes = {SpringBootClassLevel.class, SliceClassLevel.class, SpringWithoutBootClassLevel.class, SpringExtensionClassLevel.class,
      ComposedSpringClassLevel.class, InheritedSpringClassLevel.class, SliceClassLevel.NestedClass.class})
  void shouldLeaveTheContainersOfASpringTestClassToTheListener(Class<?> testClass) {
    ExtensionContext extensionContext = contextFor(testClass);

    new JupiterContainersExtension().beforeAll(extensionContext);

    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK), "The extension started the container although the listener of Spring does that");
  }

  @ParameterizedTest
  @ValueSource(classes = {DirectClassLevel.class, InheritedMethodLevel.class, ComposedClassLevel.class, DirectClassLevel.NestedMethodLevel.class})
  void shouldRejectClassLevelCombinedWithMethodLevel(Class<?> testClass) {
    ExtensionContext extensionContext = contextFor(testClass);

    assertThrowsExactly(IllegalStateException.class, () -> new JupiterContainersExtension().beforeAll(extensionContext));
  }

  @ParameterizedTest
  @ValueSource(classes = {StubsWithoutContainers.class, SpringStubsWithoutContainers.class})
  void shouldRejectStubsOnAClassWithoutAWireMockContainer(Class<?> testClass) {
    ExtensionContext extensionContext = contextFor(testClass);

    assertThrowsExactly(IllegalStateException.class, () -> new JupiterContainersExtension().beforeAll(extensionContext));
  }

  @ParameterizedTest
  @ValueSource(classes = {MethodStubsWithoutContainers.class, SpringMethodStubsWithoutContainers.class})
  void shouldRejectStubsOnAMethodWithoutAWireMockContainer(Class<?> testClass) throws NoSuchMethodException {
    ExtensionContext extensionContext = contextFor(testClass);
    doReturn(testClass.getDeclaredMethod("methodWithStub")).when(extensionContext).getRequiredTestMethod();

    assertThrowsExactly(IllegalStateException.class, () -> new JupiterContainersExtension().beforeEach(extensionContext));
  }

  @ParameterizedTest
  @ValueSource(classes = {SpringBootMethodLevel.class, SpringBootComposedMethodLevel.class, SpringBootMethodLevel.NestedMethodLevel.class,
      SliceMethodLevel.class, SpringWithoutBootMethodLevel.class, ComposedSpringMethodLevel.class})
  void shouldRejectMethodLevelOnASpringTestClass(Class<?> testClass) {
    ExtensionContext extensionContext = contextFor(testClass);

    assertThrowsExactly(IllegalStateException.class, () -> new JupiterContainersExtension().beforeEach(extensionContext));
  }

  @WireMockConfig(path = "/api/nowhere")
  static class StubsWithoutContainers {
  }

  @SpringBootTest
  @WireMockConfig(path = "/api/nowhere")
  static class SpringStubsWithoutContainers {
  }

  static class MethodStubsWithoutContainers {
    @WireMockConfig(path = "/api/nowhere")
    void methodWithStub() {
    }
  }

  @SpringBootTest
  static class SpringMethodStubsWithoutContainers {
    @WireMockConfig(path = "/api/nowhere")
    void methodWithStub() {
    }
  }

  static class MethodLevelOnly {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }
  }

  @EnableTestContainers({ContainerType.POSTGRES})
  static class DirectClassLevel {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }

    @Nested
    class NestedMethodLevel {
      @EnableTestContainers({ContainerType.WIREMOCK})
      void methodWithContainers() {
      }
    }
  }

  @EnableTestContainers({ContainerType.POSTGRES})
  static class InheritedMethodLevel extends MethodLevelOnly {
  }

  @EnablePostgresOnlyTest
  static class ComposedClassLevel {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }
  }

  @SpringBootTest
  static class SpringBootMethodLevel {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }

    @Nested
    class NestedMethodLevel {
      @EnableTestContainers({ContainerType.WIREMOCK})
      void methodWithContainers() {
      }
    }
  }

  @SpringBootTest
  static class SpringBootComposedMethodLevel {
    @EnableWireMockOnlyTest
    void methodWithContainers() {
    }
  }

  @SpringBootTest
  @EnableWireMockOnlyTest
  static class SpringBootClassLevel {
  }

  @JsonTest
  @EnableWireMockOnlyTest
  static class SliceClassLevel {
    @Nested
    class NestedClass {
    }
  }

  @SpringJUnitConfig
  @EnableWireMockOnlyTest
  static class SpringWithoutBootClassLevel {
  }

  @ExtendWith(SpringExtension.class)
  @EnableWireMockOnlyTest
  static class SpringExtensionClassLevel {
  }

  @SpringTestOfTheTeam
  @EnableWireMockOnlyTest
  static class ComposedSpringClassLevel {
  }

  static class InheritedSpringClassLevel extends SpringBootClassLevel {
  }

  @JsonTest
  static class SliceMethodLevel {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }
  }

  @SpringJUnitConfig
  static class SpringWithoutBootMethodLevel {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }
  }

  @SpringTestOfTheTeam
  static class ComposedSpringMethodLevel {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }
  }

  /**
   * A team often has an annotation of its own that carries the one of Spring.
   */
  @Retention(RetentionPolicy.RUNTIME)
  @SpringBootTest
  @interface SpringTestOfTheTeam {
  }
}
