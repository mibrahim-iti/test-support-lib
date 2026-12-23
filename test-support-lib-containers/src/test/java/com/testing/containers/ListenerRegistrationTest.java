package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.TestContextManager;
import org.springframework.test.context.TestExecutionListener;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.internal.extensions.JupiterContainersExtension;
import com.testing.containers.listeners.SelectiveContainersListener;

/**
 * A Spring test class that declares listeners of its own hides the listener that the enabling annotation brings, and its containers would not start. The
 * extension reports that. Each test first asks Spring which listeners it runs, so the rule of the extension can not drift apart from what Spring does.
 */
class ListenerRegistrationTest {
  private static ExtensionContext contextFor(Class<?> testClass) {
    ExtensionContext extensionContext = mock(ExtensionContext.class);
    doReturn(testClass).when(extensionContext).getRequiredTestClass();
    return extensionContext;
  }

  private static boolean springRunsTheListenerFor(Class<?> testClass) {
    return new TestContextManager(testClass).getTestExecutionListeners().stream().anyMatch(SelectiveContainersListener.class::isInstance);
  }

  @ParameterizedTest
  @ValueSource(classes = {NoListenersOfItsOwn.class, NamesTheListener.class, InheritsTheListener.class, NoListenersOfItsOwn.NestedWithListeners.class})
  void shouldAcceptAClassForWhichSpringRunsTheListener(Class<?> testClass) {
    ExtensionContext extensionContext = contextFor(testClass);

    assertTrue(springRunsTheListenerFor(testClass));
    assertDoesNotThrow(() -> new JupiterContainersExtension().beforeAll(extensionContext));
  }

  @ParameterizedTest
  @ValueSource(classes = {HidesTheListener.class, HidesTheListenerAndMerges.class, DoesNotInheritTheListener.class})
  void shouldRejectAClassForWhichSpringDoesNotRunTheListener(Class<?> testClass) {
    ExtensionContext extensionContext = contextFor(testClass);

    assertFalse(springRunsTheListenerFor(testClass));
    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> new JupiterContainersExtension().beforeAll(extensionContext));
    assertTrue(failure.getMessage().contains(testClass.getName()), failure.getMessage());
  }

  @SpringJUnitConfig(EmptyConfiguration.class)
  @EnableWireMockOnlyTest
  static class NoListenersOfItsOwn {
    @Nested
    @TestExecutionListeners(ListenerOfTheService.class)
    class NestedWithListeners {
    }
  }

  @SpringJUnitConfig(EmptyConfiguration.class)
  @EnableWireMockOnlyTest
  @TestExecutionListeners({ListenerOfTheService.class, SelectiveContainersListener.class})
  static class NamesTheListener {
  }

  @TestExecutionListeners(ListenerOfTheService.class)
  static class InheritsTheListener extends NoListenersOfItsOwn {
  }

  @SpringJUnitConfig(EmptyConfiguration.class)
  @EnableWireMockOnlyTest
  @TestExecutionListeners(ListenerOfTheService.class)
  static class HidesTheListener {
  }

  @SpringJUnitConfig(EmptyConfiguration.class)
  @EnableWireMockOnlyTest
  @TestExecutionListeners(listeners = ListenerOfTheService.class, mergeMode = TestExecutionListeners.MergeMode.MERGE_WITH_DEFAULTS)
  static class HidesTheListenerAndMerges {
  }

  @TestExecutionListeners(listeners = ListenerOfTheService.class, inheritListeners = false)
  static class DoesNotInheritTheListener extends NoListenersOfItsOwn {
  }

  @Configuration
  static class EmptyConfiguration {
  }

  static class ListenerOfTheService implements TestExecutionListener {
  }
}
