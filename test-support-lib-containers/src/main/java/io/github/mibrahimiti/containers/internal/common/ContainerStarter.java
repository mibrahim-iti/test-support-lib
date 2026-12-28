package io.github.mibrahimiti.containers.internal.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.testcontainers.containers.ContainerLaunchException;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Starts a container at an address where the tests reach it. {@link ServiceCheck} looks after the start whether they do; {@link HealthEndpoint} and
 * {@link MySqlGreeting} notice it during the start.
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
   * The address, when the start failed because another program has it. Testcontainers wraps the failures of a start several times.
   */
  private static Optional<String> takenAddress(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof AddressTakenException addressTaken) {
        return Optional.of(addressTaken.getAddress());
      }
    }
    return Optional.empty();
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
      try {
        container.start();
        if (ServiceCheck.answers(containerType, container, ANSWER_WITHIN_MILLIS)) {
          return container;
        }
        addresses.add("%s:%d".formatted(container.getHost(), container.getFirstMappedPort()));
        container.stop();
      } catch (ContainerLaunchException e) {
        // Testcontainers has stopped the container already
        addresses.add(takenAddress(e).orElseThrow(() -> e));
      }
    }
    throw new IllegalStateException(NO_ANSWER.formatted(containerType, ATTEMPTS, String.join(", ", addresses)));
  }
}
