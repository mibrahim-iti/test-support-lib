package io.github.mibrahimiti.containers.internal.common;

import java.util.Locale;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.model.ImageName;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The Docker images of the containers, unless a project chooses another one. Every image is pinned to a fixed version, so a new release of an image cannot
 * break the tests of the services that use this library. This is the only place to change when an image is upgraded.
 */
public enum ContainerImage {
  ARTEMIS("apache/artemis", "2.58.0"),
  AWS_EMULATOR("floci/floci", "2.7.0"),
  KAFKA("apache/kafka-native", "4.4.0"),
  MARIADB("mariadb", "12.3.4"),
  MYSQL("mysql", "9.7.4"),
  POSTGRES("postgres", "19.0-alpine"),
  REDIS("redis", "8.12.2"),
  VALKEY("valkey/valkey", "9.2.2"),
  // Not the alpine variant: it exists for amd64 only and does not start on arm64, which is what Apple Silicon needs
  WIREMOCK("wiremock/wiremock", "3.13.3");

  private final String repository;
  private final String tag;

  ContainerImage(String repository, String tag) {
    this.repository = repository;
    this.tag = tag;
  }

  public ImageName getImageName() {
    return new ImageName("%s:%s".formatted(repository, tag));
  }

  public String getRepository() {
    return repository;
  }

  /**
   * The image that a container type runs. All AWS services share the one of the emulator.
   */
  public static ContainerImage of(ContainerType containerType) {
    Assert.notNull(containerType, "containerType must not be null");

    return containerType.isAwsService() ? AWS_EMULATOR : valueOf(containerType.name());
  }

  /**
   * The name of the image in the settings of a project, such as {@code aws-emulator}.
   */
  public String getSettingName() {
    return name().toLowerCase(Locale.ROOT).replace('_', '-');
  }

  public String getTag() {
    return tag;
  }
}
