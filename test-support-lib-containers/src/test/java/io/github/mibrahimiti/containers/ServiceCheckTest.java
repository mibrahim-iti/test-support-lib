package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.testcontainers.containers.ContainerLaunchException;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.AddressTakenException;
import io.github.mibrahimiti.containers.internal.common.ContainerStarter;
import io.github.mibrahimiti.containers.internal.common.ServiceCheck;

/**
 * On a Mac, IntelliJ and a container of Docker Desktop had the same port, and the tests talked to IntelliJ. These programs stand in for both. That the real
 * services pass the check is shown by every test that starts a container.
 */
class ServiceCheckTest {
  private static final String HTTP_ANSWER = "HTTP/1.1 400 Bad Request\r\n\r\n";
  private static final String REDIS_ANSWER = "+PONG\r\n";

  private static GenericContainer<?> containerAt(FakeProgram first, FakeProgram... others) {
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
    try (FakeProgram slowRedis = new FakeProgram("", REDIS_ANSWER)) {
      assertTrue(ServiceCheck.answers(ContainerType.REDIS, containerAt(slowRedis), 10_000));
      assertEquals(2, slowRedis.connections());
    }
  }

  @Test
  void shouldGiveUpWhenAnotherFakeProgramAnswersEveryTime() throws IOException {
    try (FakeProgram ide = new FakeProgram(HTTP_ANSWER)) {
      GenericContainer<?> container = containerAt(ide);

      IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> ContainerStarter.start(ContainerType.POSTGRES, container));

      assertTrue(failure.getMessage().contains("POSTGRES was started 3 times and did not answer at 127.0.0.1:%d".formatted(ide.port())), failure.getMessage());
      verify(container, times(3)).start();
      verify(container, times(3)).stop();
    }
  }

  @Test
  void shouldNotAcceptAnAddressWhereNothingAnswers() throws IOException {
    try (FakeProgram closing = new FakeProgram("")) {
      assertFalse(ServiceCheck.answers(ContainerType.REDIS, containerAt(closing), 300));
      assertTrue(closing.connections() > 1);
    }
  }

  @ParameterizedTest
  @EnumSource(names = {"ARTEMIS", "KAFKA", "POSTGRES", "REDIS", "VALKEY"})
  void shouldRecogniseAnotherFakeProgramAtOnce(ContainerType containerType) throws IOException {
    try (FakeProgram ide = new FakeProgram(HTTP_ANSWER)) {
      assertFalse(ServiceCheck.answers(containerType, containerAt(ide), 10_000));
      assertEquals(1, ide.connections());
    }
  }

  @Test
  void shouldStartTheContainerAgainWhenAnotherFakeProgramHasItsPort() throws IOException {
    try (FakeProgram ide = new FakeProgram(HTTP_ANSWER); FakeProgram redis = new FakeProgram(REDIS_ANSWER)) {
      GenericContainer<?> container = containerAt(ide, redis);

      assertSame(container, ContainerStarter.start(ContainerType.REDIS, container));

      verify(container, times(2)).start();
      verify(container).stop();
    }
  }

  @Test
  void shouldStartTheContainerAgainWhenItsOwnWaitFindsAnotherProgram() {
    GenericContainer<?> container = mock(GenericContainer.class);
    IllegalStateException cause = new IllegalStateException("wrapped", new AddressTakenException("localhost:1"));
    doThrow(new ContainerLaunchException("The start failed", cause)).doNothing().when(container).start();

    assertSame(container, ContainerStarter.start(ContainerType.SQS, container));

    verify(container, times(2)).start();
    verify(container, never()).stop();
  }

  @Test
  void shouldNotRepeatAStartThatFailsForAnotherReason() {
    GenericContainer<?> container = mock(GenericContainer.class);
    ContainerLaunchException failure = new ContainerLaunchException("There is no such image");
    doThrow(failure).when(container).start();

    assertSame(failure, assertThrowsExactly(ContainerLaunchException.class, () -> ContainerStarter.start(ContainerType.WIREMOCK, container)));

    verify(container).start();
  }

  @Test
  void shouldStartTheContainerOnceWhenItsTypeNeedsNoCheck() {
    GenericContainer<?> container = mock(GenericContainer.class);

    assertSame(container, ContainerStarter.start(ContainerType.WIREMOCK, container));

    verify(container).start();
    verify(container, never()).stop();
  }
}
