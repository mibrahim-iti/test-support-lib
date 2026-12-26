package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.ContainerLaunchException;
import org.testcontainers.containers.wait.strategy.WaitStrategy;
import org.testcontainers.containers.wait.strategy.WaitStrategyTarget;

import io.github.mibrahimiti.containers.internal.common.AddressTakenException;
import io.github.mibrahimiti.containers.internal.common.HealthEndpoint;
import io.github.mibrahimiti.containers.internal.model.UrlPath;

class HealthEndpointTest {
  private static final String HEALTHY = "HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
  private static final int PORT = 8080;

  private static WaitStrategy health() {
    return HealthEndpoint.answers(new UrlPath("/health"), PORT);
  }

  private static WaitStrategyTarget targetAt(FakeProgram program) {
    WaitStrategyTarget target = mock(WaitStrategyTarget.class);
    when(target.getHost()).thenReturn("127.0.0.1");
    when(target.getMappedPort(PORT)).thenReturn(program.port());
    return target;
  }

  @Test
  void shouldFailWhenNothingAnswersInTime() throws IOException {
    try (FakeProgram closing = new FakeProgram("")) {
      WaitStrategy health = health().withStartupTimeout(Duration.ofSeconds(1));

      ContainerLaunchException failure = assertThrowsExactly(ContainerLaunchException.class, () -> health.waitUntilReady(targetAt(closing)));

      assertTrue(failure.getMessage().contains("/health did not answer"), failure.getMessage());
    }
  }

  @Test
  void shouldNoticeAnotherProgram() throws IOException {
    try (FakeProgram ide = new FakeProgram("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")) {
      AddressTakenException failure = assertThrowsExactly(AddressTakenException.class, () -> health().waitUntilReady(targetAt(ide)));

      assertEquals("127.0.0.1:%d".formatted(ide.port()), failure.getAddress());
    }
  }

  @Test
  void shouldWaitForAServiceThatDoesNotAnswerAtOnce() throws IOException {
    String starting = "HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
    try (FakeProgram service = new FakeProgram("", starting, HEALTHY)) {
      health().waitUntilReady(targetAt(service));

      assertTrue(service.connections() >= 3);
    }
  }
}
