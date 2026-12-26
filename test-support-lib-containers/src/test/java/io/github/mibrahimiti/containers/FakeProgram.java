package io.github.mibrahimiti.containers;

import static java.nio.charset.StandardCharsets.ISO_8859_1;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Listens on a port of its own and gives one answer per connection; the last one is repeated. It stands in for a service or for another program, such as an
 * IDE.
 */
final class FakeProgram implements AutoCloseable {
  private final String[] answers;
  private final AtomicInteger connections = new AtomicInteger();
  private final ServerSocket server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
  private final boolean speaksFirst;

  /**
   * A program that waits for a request before it answers.
   */
  FakeProgram(String... answers) throws IOException {
    this(false, answers);
  }

  private FakeProgram(boolean speaksFirst, String... answers) throws IOException {
    this.speaksFirst = speaksFirst;
    this.answers = answers;
    Thread thread = new Thread(this::serve, "fake-program");
    thread.setDaemon(true);
    thread.start();
  }

  /**
   * A program that greets the client, as MySQL does.
   */
  static FakeProgram thatGreets(String... greetings) throws IOException {
    return new FakeProgram(true, greetings);
  }

  @Override
  public void close() throws IOException {
    server.close();
  }

  InetSocketAddress address() {
    return new InetSocketAddress("127.0.0.1", port());
  }

  int connections() {
    return connections.get();
  }

  int port() {
    return server.getLocalPort();
  }

  private void serve() {
    while (!server.isClosed()) {
      try (Socket client = server.accept()) {
        String answer = answers[Math.min(connections.getAndIncrement(), answers.length - 1)];
        if (!speaksFirst) {
          // Four bytes are the shortest request without its end. Unread bytes would turn the close into a reset, which can overtake the answer
          client.getInputStream().readNBytes(4);
          client.getInputStream().skipNBytes(client.getInputStream().available());
        }
        client.getOutputStream().write(answer.getBytes(ISO_8859_1));
      } catch (IOException e) {
        // The client or the test has closed the connection
      }
    }
  }
}
