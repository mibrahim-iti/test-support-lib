package io.github.mibrahimiti.containers.internal.model;

import java.util.regex.Pattern;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The full name of a Docker image with its version, such as {@code postgres:15.10-alpine}. Without a version Docker takes the newest image, and the tests would
 * change on a day nobody changed anything.
 */
public record ImageName(String value) {
  // A tag or a digest at the end. The port of a registry, as in localhost:5000/postgres, is neither
  private static final Pattern WITH_VERSION = Pattern.compile("\\S+(:\\w[\\w.-]*|@sha256:[0-9a-f]{64})");

  /**
   * @throws IllegalArgumentException when the value is {@code null} or has no version
   */
  public ImageName {
    Assert.notNull(value, "value must not be null");
    Assert.isTrue(WITH_VERSION.matcher(value).matches(),
        () -> "An image must have a version, as in postgres:15.10-alpine, and this one is \"%s\"".formatted(value));
  }

  @Override
  public String toString() {
    return value;
  }
}
