package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Uses an annotation of the team instead of the one of the library, with the version of the team and with another one.
 */
class TeamRedisTest {
  private static void assertRedisRuns(String image) {
    String running = ContainerRegistry.getRedis().getDockerImageName();

    assertTrue(running.endsWith(image), running);
  }

  @Test
  @TeamRedis(version = "redis:8.0.2")
  void shouldRunTheVersionThatOneTestNames() {
    assertRedisRuns("redis:8.0.2");
  }

  @Test
  @TeamRedis
  void shouldRunTheVersionOfTheTeam() {
    assertRedisRuns("redis:7.4.1");
  }
}
