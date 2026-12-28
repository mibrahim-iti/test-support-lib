package io.github.mibrahimiti.containers.internal.model;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The status of an HTTP answer, such as 200.
 */
public record HttpStatus(int value) {
  /**
   * @throws IllegalArgumentException when the value is not from 100 to 599
   */
  public HttpStatus {
    Assert.isTrue(value >= 100 && value <= 599, () -> "An HTTP status must be from 100 to 599, and this one is %d".formatted(value));
  }

  @Override
  public String toString() {
    return String.valueOf(value);
  }
}
