package com.testing.containers.enums;

/**
 * The Docker images of the containers. Every image is pinned to a fixed version, so a new release of an image cannot break the tests of the services that use
 * this library. This is the only place to change when an image is upgraded.
 */
public enum ContainerImage {
  ARTEMIS("apache/activemq-artemis", "2.44.0"),
  // Newer LocalStack images (2026.03.0 and later) do not start without a LOCALSTACK_AUTH_TOKEN
  LOCALSTACK("localstack/localstack", "4.14.0"),
  POSTGRES("postgres", "18.3-alpine"),
  REDIS("redis", "8.12.0"),
  VALKEY("valkey/valkey", "9.1.2"),
  WIREMOCK("wiremock/wiremock", "3.13.2-alpine");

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
