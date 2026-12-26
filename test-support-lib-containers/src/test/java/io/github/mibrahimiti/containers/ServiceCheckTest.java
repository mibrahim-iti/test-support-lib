package io.github.mibrahimiti.containers;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.ContainerStarter;
import io.github.mibrahimiti.containers.internal.common.ServiceCheck;

/**
 * On a Mac, IntelliJ and a container of Docker Desktop had the same port, and the tests talked to IntelliJ. These programs stand in for both. That the real
 * services pass the check is shown by every test that starts a container.
 */
class ServiceCheckTest {
  private static final String HTTP_ANSWER = "HTTP/1.1 400 Bad Request\r\n\r\n";
  private static final String REDIS_ANSWER = "+PONG\r\n";

  private static GenericContainer<?> containerAt(Program first, Program... others) {
    GenericContainer<?> container = mock(GenericContainer.class);
    Integer[] otherPorts = new Integer[others.length];
    for (int index = 0; index < others.length; index++) {
      otherPorts[index] = others[index].port();
    }
    when(container.getHost()).thenReturn("127.0.0.1");
    when(container.getMappedPort(anyInt())).thenReturn(first.port(), otherPorts);
    when(container.getFirstMappedPort()).thenReturn(first.port());
    return container;
  }

  @Test
  void shouldAskAgainWhenTheConnectionIsClosedAtFirst() throws IOException {
    try (Program slowRedis = new Program("", REDIS_ANSWER)) {
      assertTrue(ServiceCheck.answers(ContainerType.REDIS, containerAt(slowRedis), 10_000));
      assertEquals(2, slowRedis.connections());
    }
  }

  @Test
  void shouldGiveUpWhenAnotherProgramAnswersEveryTime() throws IOException {
    try (Program ide = new Program(HTTP_ANSWER)) {
      GenericContainer<?> container = containerAt(ide);

      IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> ContainerStarter.start(ContainerType.POSTGRES, container));

      assertTrue(failure.getMessage().contains("POSTGRES was started 3 times and did not answer at 127.0.0.1:%d".formatted(ide.port())), failure.getMessage());
      verify(container, times(3)).start();
      verify(container, times(3)).stop();
    }
  }

  @Test
  void shouldNotAcceptAnAddressWhereNothingAnswers() throws IOException {
    try (Program closing = new Program("")) {
      assertFalse(ServiceCheck.answers(ContainerType.REDIS, containerAt(closing), 300));
      assertTrue(closing.connections() > 1);
    }
  }

  @ParameterizedTest
  @EnumSource(names = {"ARTEMIS", "KAFKA", "POSTGRES", "REDIS", "VALKEY"})
  void shouldRecogniseAnotherProgramAtOnce(ContainerType containerType) throws IOException {
    try (Program ide = new Program(HTTP_ANSWER)) {
      assertFalse(ServiceCheck.answers(containerType, containerAt(ide), 10_000));
      assertEquals(1, ide.connections());
    }
  }

  @Test
  void shouldStartTheContainerAgainWhenAnotherProgramHasItsPort() throws IOException {
    try (Program ide = new Program(HTTP_ANSWER); Program redis = new Program(REDIS_ANSWER)) {
      GenericContainer<?> container = containerAt(ide, redis);

      assertSame(container, ContainerStarter.start(ContainerType.REDIS, container));

      verify(container, times(2)).start();
      verify(container).stop();
    }
  }

  @Test
  void shouldStartTheContainerOnceWhenItsTypeNeedsNoCheck() {
    GenericContainer<?> container = mock(GenericContainer.class);

    assertSame(container, ContainerStarter.start(ContainerType.WIREMOCK, container));

    verify(container).start();
    verify(container, never()).stop();
  }

  /**
   * Listens on a port of its own and gives one answer per connection; the last one is repeated.
   */
  private static final class Program implements AutoCloseable {
    private final String[] answers;
    private final AtomicInteger connections = new AtomicInteger();
    private final ServerSocket server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));

    private Program(String... answers) throws IOException {
      this.answers = answers;
      Thread thread = new Thread(this::serve, "program");
      thread.setDaemon(true);
      thread.start();
    }

    @Override
    public void close() throws IOException {
      server.close();
    }

    private int connections() {
      return connections.get();
    }

    private int port() {
      return server.getLocalPort();
    }

    private void serve() {
      while (!server.isClosed()) {
        try (Socket client = server.accept()) {
          String answer = answers[Math.min(connections.getAndIncrement(), answers.length - 1)];
          // Four bytes are the shortest request without its end. Unread bytes would turn the close into a reset, which can overtake the answer
          client.getInputStream().readNBytes(4);
          client.getInputStream().skipNBytes(client.getInputStream().available());
          client.getOutputStream().write(answer.getBytes(ISO_8859_1));
        } catch (IOException e) {
          // The client or the test has closed the connection
        }
      }
    }
  }
}
