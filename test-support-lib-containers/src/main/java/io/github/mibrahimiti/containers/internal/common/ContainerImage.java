package io.github.mibrahimiti.containers.internal.common;

/**
 * The Docker images of the containers. Every image is pinned to a fixed version, so a new release of an image cannot break the tests of the services that use
 * this library. This is the only place to change when an image is upgraded.
 */
public enum ContainerImage {
  ARTEMIS("apache/activemq-artemis", "2.44.0"),
  // The emulator of the AWS services
  FLOCI("floci/floci", "2.4.0"),
  POSTGRES("postgres", "18.3-alpine"),
  REDIS("redis", "8.12.0"),
  VALKEY("valkey/valkey", "9.1.2"),
  // Not the alpine variant: it exists for amd64 only and does not start on arm64, which is what Apple Silicon needs
  WIREMOCK("wiremock/wiremock", "3.13.2");

  private final String repository;
  private final String tag;

  ContainerImage(String repository, String tag) {
    this.repository = repository;
    this.tag = tag;
  }

  public String getRepository() {
    return repository;
  }

  public String getTag() {
    return tag;
  }
}
