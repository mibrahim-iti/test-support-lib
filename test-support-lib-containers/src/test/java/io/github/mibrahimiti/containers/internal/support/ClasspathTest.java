package io.github.mibrahimiti.containers.internal.support;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClasspathTest {
  /**
   * Finds a class whose superclass is not there, as it happens when a project has only one of two libraries.
   */
  private static ClassLoader withABrokenClass() {
    return new ClassLoader() {
      @Override
      protected Class<?> findClass(String name) {
        throw new NoClassDefFoundError("com/example/Superclass");
      }
    };
  }

  @Test
  void shouldFindAClassThatIsThere() {
    assertTrue(Classpath.has(ClasspathTest.class.getName(), ClasspathTest.class.getClassLoader()));
  }

  @Test
  void shouldNotFindAClassThatIsMissingOrCannotBeLoaded() {
    assertFalse(Classpath.has("com.example.Missing", ClasspathTest.class.getClassLoader()));
    assertFalse(Classpath.has("com.example.Broken", withABrokenClass()));
  }
}
