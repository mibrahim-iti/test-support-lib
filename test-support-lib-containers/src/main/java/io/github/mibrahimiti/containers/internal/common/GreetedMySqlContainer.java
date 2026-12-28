package io.github.mibrahimiti.containers.internal.common;

import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;

import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * MySQL that makes sure that the server answers at its address before its driver connects, see {@link MySqlGreeting}.
 */
final class GreetedMySqlContainer extends MySQLContainer {
  /**
   * @throws IllegalArgumentException when the image is {@code null}
   */
  GreetedMySqlContainer(DockerImageName image) {
    super(requireImage(image));
  }

  private static DockerImageName requireImage(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return image;
  }

  @Override
  protected void waitUntilContainerStarted() {
    InetSocketAddress address = new InetSocketAddress(getHost(), getMappedPort(MYSQL_PORT));
    MySqlGreeting.await(address, this::getLogs, TimeUnit.SECONDS.toMillis(getStartupTimeoutSeconds()));
    super.waitUntilContainerStarted();
  }
}
