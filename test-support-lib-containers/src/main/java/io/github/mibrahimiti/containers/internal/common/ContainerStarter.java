package io.github.mibrahimiti.containers.internal.common;

import java.util.ArrayList;
import java.util.List;

import org.springframework.util.Assert;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts a container at an address where the tests reach it, see {@link ServiceCheck}.
 */
public final class ContainerStarter {
  private static final long ANSWER_WITHIN_MILLIS = 10_000;
  private static final int ATTEMPTS = 3;
  private static final String NO_ANSWER = """
      The container for %s was started %d times and did not answer at %s. Either another program of this computer, such as an IDE, listens on the same \
      ports, or the image runs something else\
      """;

  private ContainerStarter() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Starts the container, and once more when another program answers at its address: every start gets another port.
   *
   * @return the container that was given
   * @throws IllegalStateException when the service does not answer after several starts. The container has stopped then
   */
  public static <C extends GenericContainer<?>> C start(ContainerType containerType, C container) {
    Assert.notNull(containerType, "containerType must not be null");
    Assert.notNull(container, "container must not be null");

    List<String> addresses = new ArrayList<>();
    while (addresses.size() < ATTEMPTS) {
      container.start();
      if (ServiceCheck.answers(containerType, container, ANSWER_WITHIN_MILLIS)) {
        return container;
      }
      addresses.add("%s:%d".formatted(container.getHost(), container.getFirstMappedPort()));
      container.stop();
    }
    throw new IllegalStateException(NO_ANSWER.formatted(containerType, ATTEMPTS, String.join(", ", addresses)));
  }
}
