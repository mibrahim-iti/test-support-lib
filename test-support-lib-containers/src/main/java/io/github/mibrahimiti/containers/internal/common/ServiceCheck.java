package io.github.mibrahimiti.containers.internal.common;

import static java.nio.charset.StandardCharsets.ISO_8859_1;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Finds out whether the service of a container answers at its address, or another program of this computer. An IDE listens on many ports of 127.0.0.1, and
 * Docker Desktop can give a container one of the same numbers. The tests would then talk to the IDE, and wait or fail with a message that helps nobody.
 */
public final class ServiceCheck {
  private static final int ATTEMPT_MILLIS = 2_000;
  private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(100);
  private static final Greeting REDIS_GREETING = new Greeting(6379, "PING\r\n", 1, "[+-]");
  // The other containers count as started only after a request to the service itself, which notices another program as well
  private static final Map<ContainerType, Greeting> GREETINGS = new EnumMap<>(Map.of(
      ContainerType.ARTEMIS, new Greeting(61616, "AMQP\u0003\u0001\u0000\u0000", 4, "AMQP"),
      // Asks which requests the broker knows. The answer has a length of four bytes and then the number of the request, which is 7
      ContainerType.KAFKA, new Greeting(9092, "\u0000\u0000\u0000\n\u0000\u0012\u0000\u0000\u0000\u0000\u0000\u0007\u00ff\u00ff", 8, ".{4}\u0000{3}\u0007"),
      // Asks for an encrypted connection. PostgreSQL says S for yes or N for no
      ContainerType.POSTGRES, new Greeting(5432, "\u0000\u0000\u0000\b\u0004\u00d2\u0016/", 1, "[SN]"),
      ContainerType.REDIS, REDIS_GREETING,
      ContainerType.VALKEY, REDIS_GREETING));

  private ServiceCheck() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Whether the service answers at the address that the tests will use. A service that is silent or closes the connection is asked again until the time is
   * over; something that speaks another language is not.
   *
   * @return {@code true} as well for a container type that needs no check
   */
  public static boolean answers(ContainerType containerType, GenericContainer<?> container, long timeoutMillis) {
    Assert.notNull(containerType, "containerType must not be null");
    Assert.notNull(container, "container must not be null");

    Greeting greeting = GREETINGS.get(containerType);
    if (greeting == null) {
      return true;
    }

    InetSocketAddress address = new InetSocketAddress(container.getHost(), container.getMappedPort(greeting.port()));
    long start = System.nanoTime();
    do {
      String answer = answerTo(greeting, address);
      if (!answer.isEmpty()) {
        return answer.matches("(?s)" + greeting.answer());
      }
      LockSupport.parkNanos(PAUSE_NANOS);
    } while (System.nanoTime() - start < TimeUnit.MILLISECONDS.toNanos(timeoutMillis));
    return false;
  }

  /**
   * The first bytes of the answer, one character for each. Empty when nothing or too little came.
   */
  private static String answerTo(Greeting greeting, InetSocketAddress address) {
    try (Socket socket = new Socket()) {
      socket.connect(address, ATTEMPT_MILLIS);
      socket.setSoTimeout(ATTEMPT_MILLIS);
      socket.getOutputStream().write(greeting.request().getBytes(ISO_8859_1));
      return new String(socket.getInputStream().readNBytes(greeting.answerLength()), ISO_8859_1);
    } catch (IOException e) {
      return "";
    }
  }

  /**
   * The smallest thing a client can say to a service, and what the service answers.
   *
   * @param port         the port in the container
   * @param answerLength how many bytes of the answer are read
   * @param answer       a regular expression for these bytes
   */
  private record Greeting(int port, String request, int answerLength, String answer) {
  }
}
