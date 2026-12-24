package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;
import io.github.mibrahimiti.containers.annotations.cache.EnableValkey;
import io.github.mibrahimiti.containers.annotations.messaging.EnableArtemis;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * On a plain JUnit class the annotations can stand on single test methods. The containers then live for that method only.
 */
class MethodLevelContainersTest {
  private static final int ARTEMIS_PORT = 61616;
  private static final int REDIS_PORT = 6379;

  /**
   * Speaks the Redis protocol over a plain socket, so the test needs no Redis client.
   */
  private static String ping(GenericContainer<?> container) throws IOException {
    try (Socket socket = new Socket(container.getHost(), container.getMappedPort(REDIS_PORT))) {
      socket.setSoTimeout(5_000);
      socket.getOutputStream().write("PING\r\n".getBytes(StandardCharsets.US_ASCII));
      socket.getOutputStream().flush();
      return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII)).readLine();
    }
  }

  @Test
  @EnableArtemis
  void artemisShouldAcceptAConnection() throws IOException {
    ArtemisContainer artemis = ContainerRegistry.getArtemis();

    try (Socket socket = new Socket(artemis.getHost(), artemis.getMappedPort(ARTEMIS_PORT))) {
      assertTrue(socket.isConnected());
    }
  }

  @Test
  @EnableRedis
  void redisShouldAnswerAPing() throws IOException {
    assertEquals("+PONG", ping(ContainerRegistry.getRedis()));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.VALKEY));
  }

  @Test
  void shouldStartNothingForAMethodWithoutAnAnnotation() {
    for (ContainerType containerType : ContainerType.values()) {
      assertFalse(ContainerRegistry.isEnabled(containerType), containerType + " is enabled");
    }
  }

  @Test
  @EnableValkey
  void valkeyShouldAnswerAPing() throws IOException {
    assertEquals("+PONG", ping(ContainerRegistry.getValkey()));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.REDIS));
  }
}
