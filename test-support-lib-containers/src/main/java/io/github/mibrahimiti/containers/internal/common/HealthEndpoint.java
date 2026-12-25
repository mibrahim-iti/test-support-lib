package io.github.mibrahimiti.containers.internal.common;

import java.util.concurrent.TimeUnit;

import org.rnorth.ducttape.ratelimits.RateLimiterBuilder;
import org.springframework.util.Assert;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitStrategy;

import io.github.mibrahimiti.containers.internal.model.UrlPath;

/**
 * Waits for a container until an address in it answers. Testcontainers asks once per second, and all containers of the JVM share that limit, so a container
 * that is ready after a moment would still wait for its turn.
 */
public final class HealthEndpoint {
  private static final int REQUESTS_PER_SECOND = 20;

  private HealthEndpoint() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Counts a container as started once the path answers with the status 200.
   */
  public static WaitStrategy answers(UrlPath path, int port) {
    Assert.notNull(path, "path must not be null");

    return Wait.forHttp(path.value())
        .forPort(port)
        .forStatusCode(200)
        .withRateLimiter(RateLimiterBuilder.newBuilder().withRate(REQUESTS_PER_SECOND, TimeUnit.SECONDS).withConstantThroughput().build());
  }
}
