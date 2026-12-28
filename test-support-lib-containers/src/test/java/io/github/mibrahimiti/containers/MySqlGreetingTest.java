package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.mibrahimiti.containers.internal.common.AddressTakenException;
import io.github.mibrahimiti.containers.internal.common.MySqlGreeting;

/**
 * MySQL and MariaDB speak first, so an IDE at their address stays silent, and the driver would wait for ever. That the real servers pass is shown by every
 * test that starts them.
 */
class MySqlGreetingTest {
  private static final String IS_LISTENING = "ready for connections. Version: '9.7.4'  socket: '/var/run/mysqld/mysqld.sock'  port: 3306";
  private static final String IS_SET_UP = "ready for connections. Version: '9.7.4'  socket: '/var/run/mysqld/mysqld.sock'  port: 0";
  private static final int LONG_ENOUGH = 30_000;

  @ParameterizedTest
  @ValueSource(strings = {"J\u0000\u0000\u0000\n9.7.4", "X\u0000\u0000\u0000\n12.3.4-MariaDB", "E\u0000\u0000\u0000\u00ffj\u0004Host is blocked"})
  void shouldAcceptWhatTheServerSays(String greeting) throws IOException {
    try (FakeProgram mySql = FakeProgram.thatGreets("", greeting)) {
      MySqlGreeting.await(mySql.address(), () -> IS_LISTENING, LONG_ENOUGH);

      assertEquals(2, mySql.connections());
    }
  }

  @Test
  void shouldNoticeAProgramThatGreetsInAnotherWay() throws IOException {
    try (FakeProgram ssh = FakeProgram.thatGreets("SSH-2.0-OpenSSH")) {
      assertThrowsExactly(AddressTakenException.class, () -> MySqlGreeting.await(ssh.address(), () -> IS_SET_UP, LONG_ENOUGH));
    }
  }

  @Test
  void shouldNoticeASilentProgramOnceMySqlListens() throws IOException {
    try (FakeProgram ide = new FakeProgram("HTTP/1.1 400 Bad Request\r\n\r\n")) {
      AddressTakenException failure =
          assertThrowsExactly(AddressTakenException.class, () -> MySqlGreeting.await(ide.address(), () -> IS_LISTENING, LONG_ENOUGH));

      assertEquals("127.0.0.1:%d".formatted(ide.port()), failure.getAddress());
    }
  }

  @Test
  void shouldSayNothingAboutSilenceWhileMySqlIsSetUp() throws IOException {
    try (FakeProgram silent = new FakeProgram("")) {
      MySqlGreeting.await(silent.address(), () -> IS_SET_UP, 1_000);

      assertTrue(silent.connections() > 0);
    }
  }
}
