package io.github.mibrahimiti.containers.internal.model;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The path of a stub, with a query if it has one, such as {@code /api/greeting?name=Anna}.
 */
public record UrlPath(String value) {
  /**
   * @throws IllegalArgumentException when the value is {@code null} or does not start with a slash. WireMock would accept it, and no request would ever match
   */
  public UrlPath {
    Assert.notNull(value, "value must not be null");
    Assert.isTrue(value.startsWith("/"), () -> "A path must start with a slash, and this one is \"%s\"".formatted(value));
  }

  @Override
  public String toString() {
    return value;
  }
}
