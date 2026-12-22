package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;

import com.testing.containers.annotations.EnablePostgresOnlyTest;
import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.extensions.JupiterContainersExtension;

/**
 * Class-level and method-level containers must not be combined, because the cleanup after the method stops all containers. A {@code @Nested} class counts
 * with the class around it.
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
  @ValueSource(classes = {SpringBootMethodLevel.class, SpringBootComposedMethodLevel.class, SpringBootMethodLevel.NestedMethodLevel.class})
  void shouldRejectMethodLevelOnSpringBootTest(Class<?> testClass) {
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
}
