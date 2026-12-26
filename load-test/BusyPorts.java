import static java.nio.charset.StandardCharsets.ISO_8859_1;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.Iterator;
import java.util.Random;

/**
 * Behaves like an IDE with very many open ports: listens on 127.0.0.1 on a part of the ports that Docker Desktop gives to containers, waits for a request and
 * answers it with an HTTP error. Every connection is printed. It only listens on this computer, and stops with Ctrl+C.
 *
 * java BusyPorts.java [how many ports, 1600 when left out]
 */
public class BusyPorts {
  private static final int FIRST = 49_152;
  private static final int LAST = 65_535;

  public static void main(String[] arguments) throws IOException {
    int wanted = arguments.length > 0 ? Integer.parseInt(arguments[0]) : 1_600;
    Selector selector = Selector.open();
    InetAddress local = InetAddress.getByName("127.0.0.1");
    int open = 0;
    for (int port : new Random(1).ints(FIRST, LAST + 1).distinct().limit(LAST - FIRST + 1L).toArray()) {
      if (open == wanted) {
        break;
      }
      ServerSocketChannel server = ServerSocketChannel.open();
      try {
        server.bind(new InetSocketAddress(local, port), 50);
        server.configureBlocking(false);
        server.register(selector, SelectionKey.OP_ACCEPT);
        open++;
      } catch (IOException e) {
        server.close();
      }
    }
    System.out.printf("Listening on %d of %d ports. Stop with Ctrl+C%n", open, LAST - FIRST + 1);

    byte[] answer = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(ISO_8859_1);
    int connections = 0;
    while (true) {
      selector.select();
      for (Iterator<SelectionKey> keys = selector.selectedKeys().iterator(); keys.hasNext();) {
        SelectionKey key = keys.next();
        keys.remove();
        try {
          if (key.isAcceptable()) {
            SocketChannel client = ((ServerSocketChannel) key.channel()).accept();
            if (client != null) {
              System.out.printf("%d. A client reached port %d instead of a container%n", ++connections, client.socket().getLocalPort());
              client.configureBlocking(false);
              client.register(selector, SelectionKey.OP_READ);
            }
          } else {
            SocketChannel client = (SocketChannel) key.channel();
            if (client.read(ByteBuffer.allocate(4_096)) != 0) {
              client.write(ByteBuffer.wrap(answer));
              client.close();
            }
          }
        } catch (IOException e) {
          key.channel().close();
        }
      }
    }
  }
}
