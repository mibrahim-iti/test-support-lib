package io.github.mibrahimiti.containers.internal.common;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Waits for the greeting of MySQL or MariaDB, which speak first. Their drivers wait for that without a limit, so with another program at the address, which
 * waits for the client in turn, a test run would hang.
 */
public final class MySqlGreeting {
  // The server listens inside the container before it is set up, and says "port: 0" then
  private static final String IS_LISTENING = "port: 3306";
  private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(100);
  private static final int SILENCE_MILLIS = 2_000;
  // The length of three bytes, a number, and then the version of the protocol, or 255 for an error
  private static final int GREETING_LENGTH = 5;
  private static final int PROTOCOL_VERSION = 10;
  private static final int ERROR = 255;

  private MySqlGreeting() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Returns when the server has greeted, or when the time is over, which says nothing about the address.
   *
   * @param log what the container has written so far. Silence only counts when the server says there that it listens
   * @throws AddressTakenException when another program is at the address
   */
  public static void await(InetSocketAddress address, Supplier<String> log, long timeoutMillis) {
    Assert.notNull(address, "address must not be null");
    Assert.notNull(log, "log must not be null");

    long start = System.nanoTime();
    while (System.nanoTime() - start < TimeUnit.MILLISECONDS.toNanos(timeoutMillis)) {
      try (Socket socket = new Socket()) {
        socket.connect(address, SILENCE_MILLIS);
        socket.setSoTimeout(SILENCE_MILLIS);
        byte[] greeting = socket.getInputStream().readNBytes(GREETING_LENGTH);
        if (greeting.length == GREETING_LENGTH) {
          int kind = Byte.toUnsignedInt(greeting[GREETING_LENGTH - 1]);
          if (kind == PROTOCOL_VERSION || kind == ERROR) {
            return;
          }
          throw taken(address);
        }
      } catch (SocketTimeoutException e) {
        if (log.get().contains(IS_LISTENING)) {
          throw taken(address);
        }
      } catch (IOException e) {
        // Nothing listens in the container yet
      }
      LockSupport.parkNanos(PAUSE_NANOS);
    }
  }

  private static AddressTakenException taken(InetSocketAddress address) {
    return new AddressTakenException("%s:%d".formatted(address.getHostString(), address.getPort()));
  }
}
