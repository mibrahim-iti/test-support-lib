package io.github.mibrahimiti.containers.common;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.internal.common.HealthEndpoint;
import io.github.mibrahimiti.containers.internal.model.UrlPath;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * A WireMock server in a container. It counts as started once the health endpoint of WireMock answers, so stubs can be registered right after the start.
 */
public final class WireMockContainer extends GenericContainer<WireMockContainer> {
  public static final int PORT = 8080;

  /**
   * @throws IllegalArgumentException when the image is {@code null}
   */
  public WireMockContainer(DockerImageName dockerImageName) {
    super(requireImage(dockerImageName));
    addExposedPort(PORT);
    setWaitStrategy(HealthEndpoint.answers(new UrlPath("/__admin/health"), PORT));
  }

  private static DockerImageName requireImage(DockerImageName dockerImageName) {
    Assert.notNull(dockerImageName, "dockerImageName must not be null");

    return dockerImageName;
  }

  /**
   * The address of the WireMock server as seen from the test, without a trailing slash.
   */
  public String getBaseUrl() {
    return "http://%s:%d".formatted(getHost(), getPort());
  }

  /**
   * The port on the host that leads to the WireMock server in the container.
   */
  public int getPort() {
    return getMappedPort(PORT);
  }
}
