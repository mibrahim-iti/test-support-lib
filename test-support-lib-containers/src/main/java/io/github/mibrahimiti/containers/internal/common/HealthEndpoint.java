package io.github.mibrahimiti.containers.internal.common;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.testcontainers.containers.ContainerLaunchException;
import org.testcontainers.containers.wait.strategy.AbstractWaitStrategy;
import org.testcontainers.containers.wait.strategy.WaitStrategy;

import io.github.mibrahimiti.containers.internal.model.UrlPath;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Waits for a container until an address in it answers. Testcontainers asks once per second, and all containers of the JVM share that limit, so a container
 * that is ready after a moment would still wait for its turn.
 */
public final class HealthEndpoint {
  private HealthEndpoint() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Counts a container as started once the path answers with the status 200. When something else answers there for three seconds, it is not the service of the
   * container: as long as that starts, nothing answers. The wait ends with an {@link AddressTakenException} then.
   */
  public static WaitStrategy answers(UrlPath path, int port) {
    Assert.notNull(path, "path must not be null");

    return new HealthWaitStrategy(path, port);
  }

  private static final class HealthWaitStrategy extends AbstractWaitStrategy {
    private static final int NO_ANSWER = 0;
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(50);
    private static final int REQUEST_MILLIS = 2_000;
    private static final Duration WRONG_ANSWERS = Duration.ofSeconds(3);

    private final UrlPath path;
    private final int port;

    private HealthWaitStrategy(UrlPath path, int port) {
      this.path = path;
      this.port = port;
    }

    /**
     * The status of the answer, or {@link #NO_ANSWER} when nothing answers over HTTP.
     */
    private static int statusOf(URI address) {
      try {
        HttpURLConnection connection = (HttpURLConnection) address.toURL().openConnection();
        connection.setConnectTimeout(REQUEST_MILLIS);
        connection.setReadTimeout(REQUEST_MILLIS);
        connection.setInstanceFollowRedirects(false);
        try {
          return connection.getResponseCode();
        } finally {
          connection.disconnect();
        }
      } catch (IOException e) {
        return NO_ANSWER;
      }
    }

    @Override
    protected void waitUntilReady() {
      String host = waitStrategyTarget.getHost();
      int mappedPort = waitStrategyTarget.getMappedPort(port);
      URI address = URI.create("http://%s:%d%s".formatted(host, mappedPort, path));
      long start = System.nanoTime();
      long lastWithoutAnswer = start;

      while (System.nanoTime() - start < startupTimeout.toNanos()) {
        int status = statusOf(address);
        if (status == HttpURLConnection.HTTP_OK) {
          return;
        }
        if (status == NO_ANSWER) {
          lastWithoutAnswer = System.nanoTime();
        } else if (System.nanoTime() - lastWithoutAnswer > WRONG_ANSWERS.toNanos()) {
          throw new AddressTakenException("%s:%d".formatted(host, mappedPort));
        }
        LockSupport.parkNanos(PAUSE_NANOS);
      }
      throw new ContainerLaunchException("%s did not answer with the status 200 within %d seconds".formatted(address, startupTimeout.toSeconds()));
    }
  }
}
