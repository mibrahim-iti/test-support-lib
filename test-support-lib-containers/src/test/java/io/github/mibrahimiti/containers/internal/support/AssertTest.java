package io.github.mibrahimiti.containers.internal.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class AssertTest {
  private static final String MESSAGE = "This is not allowed";

  private static void assertRejected(Executable check) {
    assertEquals(MESSAGE, assertThrowsExactly(IllegalArgumentException.class, check).getMessage());
  }

  @Test
  void shouldAcceptWhatIsThere() {
    assertDoesNotThrow(() -> {
      Assert.hasText("text", MESSAGE);
      Assert.isTrue(true, () -> MESSAGE);
      Assert.notEmpty(List.of("one"), MESSAGE);
      Assert.notNull("text", MESSAGE);
    });
  }

  @Test
  void shouldRejectWhatIsMissing() {
    assertRejected(() -> Assert.hasText(null, MESSAGE));
    assertRejected(() -> Assert.hasText(" ", MESSAGE));
    assertRejected(() -> Assert.isTrue(false, () -> MESSAGE));
    assertRejected(() -> Assert.notEmpty(null, MESSAGE));
    assertRejected(() -> Assert.notEmpty(List.of(), MESSAGE));
    assertRejected(() -> Assert.notNull(null, MESSAGE));
  }
}
