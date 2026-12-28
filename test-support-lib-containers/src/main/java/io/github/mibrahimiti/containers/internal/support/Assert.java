package io.github.mibrahimiti.containers.internal.support;

import java.util.Collection;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * Checks what a method or constructor gets. A project without Spring has no {@code Assert} of Spring, so the library has its own.
 */
public final class Assert {
  private Assert() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * @throws IllegalArgumentException when the text is {@code null} or blank
   */
  public static void hasText(@Nullable String text, String message) {
    isTrue(text != null && !text.isBlank(), () -> message);
  }

  /**
   * @throws IllegalArgumentException when the condition does not hold. Only then the message is built
   */
  public static void isTrue(boolean condition, Supplier<String> message) {
    notNull(message, "message must not be null");

    if (!condition) {
      throw new IllegalArgumentException(message.get());
    }
  }

  /**
   * @throws IllegalArgumentException when the collection is {@code null} or empty
   */
  public static void notEmpty(@Nullable Collection<?> collection, String message) {
    isTrue(collection != null && !collection.isEmpty(), () -> message);
  }

  /**
   * @throws IllegalArgumentException when the object is {@code null}
   */
  public static void notNull(@Nullable Object object, String message) {
    if (object == null) {
      throw new IllegalArgumentException(message);
    }
  }
}
