package io.github.mibrahimiti.containers.internal.model;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The name of a Spring profile, such as {@code test}.
 */
public record ProfileName(String value) {
  /**
   * @throws IllegalArgumentException when the value is {@code null} or blank
   */
  public ProfileName {
    Assert.hasText(value, "The name of a profile must not be empty");
  }

  @Override
  public String toString() {
    return value;
  }
}
