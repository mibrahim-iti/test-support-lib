package io.github.mibrahimiti.containers.common;

import java.net.URI;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.internal.common.HealthEndpoint;
import io.github.mibrahimiti.containers.internal.model.UrlPath;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * An emulator of the AWS services in a container. One container serves every AWS service on the same port, and it counts as started once its health endpoint
 * answers. The class names no product, so the image behind it can change without a change for the tests that use it.
 */
public final class AwsEmulatorContainer extends GenericContainer<AwsEmulatorContainer> {
  public static final int PORT = 4566;
  private static final String ACCESS_KEY = "test";
  private static final String REGION = "us-east-1";
  private static final String SECRET_KEY = "test";

  /**
   * @throws IllegalArgumentException when the image is {@code null}
   */
  public AwsEmulatorContainer(DockerImageName dockerImageName) {
    super(requireImage(dockerImageName));
    addExposedPort(PORT);
    setWaitStrategy(HealthEndpoint.answers(new UrlPath("/_localstack/health"), PORT));
  }

  private static DockerImageName requireImage(DockerImageName dockerImageName) {
    Assert.notNull(dockerImageName, "dockerImageName must not be null");

    return dockerImageName;
  }

  /**
   * The access key an AWS client uses for the emulator. The emulator accepts any value, so this one is only a convention.
   */
  public String getAccessKey() {
    return ACCESS_KEY;
  }

  /**
   * The address of the emulator as seen from the test. Every AWS client uses it as its endpoint.
   */
  public URI getEndpoint() {
    return URI.create("http://%s:%d".formatted(getHost(), getMappedPort(PORT)));
  }

  /**
   * The region an AWS client uses for the emulator.
   */
  public String getRegion() {
    return REGION;
  }

  /**
   * The secret key an AWS client uses for the emulator. The emulator accepts any value, so this one is only a convention.
   */
  public String getSecretKey() {
    return SECRET_KEY;
  }
}
