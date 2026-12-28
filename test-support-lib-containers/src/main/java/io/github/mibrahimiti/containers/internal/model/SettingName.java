package io.github.mibrahimiti.containers.internal.model;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The name of a setting of the library, such as {@code test-support-lib.images.postgres}.
 */
public record SettingName(String value) {
  private static final String PREFIX = "test-support-lib.";

  /**
   * @throws IllegalArgumentException when the value is {@code null} or not the name of a setting of the library
   */
  public SettingName {
    Assert.notNull(value, "value must not be null");
    Assert.isTrue(value.startsWith(PREFIX) && value.length() > PREFIX.length(),
        () -> "The name of a setting must start with %s, and this one is \"%s\"".formatted(PREFIX, value));
  }

  @Override
  public String toString() {
    return value;
  }
}
