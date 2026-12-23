package io.github.mibrahimiti.containers.common;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * A WireMock server in a container. It counts as started once the health endpoint of WireMock answers, so stubs can be registered right after the start.
 */
public final class WireMockContainer extends GenericContainer<WireMockContainer> {
  public static final int PORT = 8080;

  public WireMockContainer(DockerImageName dockerImageName) {
    super(dockerImageName);
    withExposedPorts(PORT);
    waitingFor(Wait.forHttp("/__admin/health").forPort(PORT).forStatusCode(200));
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
