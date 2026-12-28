package io.github.mibrahimiti.containers.internal.common;

import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;

import org.testcontainers.mariadb.MariaDBContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * MariaDB that makes sure that the server answers at its address before its driver connects. It greets as MySQL does, see {@link MySqlGreeting}.
 */
final class GreetedMariaDbContainer extends MariaDBContainer {
  private static final int PORT = 3306;

  /**
   * @throws IllegalArgumentException when the image is {@code null}
   */
  GreetedMariaDbContainer(DockerImageName image) {
    super(requireImage(image));
  }

  private static DockerImageName requireImage(DockerImageName image) {
    Assert.notNull(image, "image must not be null");

    return image;
  }

  @Override
  protected void waitUntilContainerStarted() {
    InetSocketAddress address = new InetSocketAddress(getHost(), getMappedPort(PORT));
    MySqlGreeting.await(address, this::getLogs, TimeUnit.SECONDS.toMillis(getStartupTimeoutSeconds()));
    super.waitUntilContainerStarted();
  }
}
