package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Uses an annotation of the team instead of the ones of the library. The library has to find the images and the stubs inside it without Spring.
 */
class TeamContainersTest {
  private static void assertRedisRuns(String image) {
    String running = ContainerRegistry.getRedis().getDockerImageName();

    assertTrue(running.endsWith(image), running);
  }

  private static int statusOf(String path) throws IOException, InterruptedException {
    WireMockContainer wireMock = ContainerRegistry.getWireMock();
    URI address = URI.create("http://%s:%d%s".formatted(wireMock.getHost(), wireMock.getPort(), path));

    return HttpClient.newHttpClient().send(HttpRequest.newBuilder(address).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
  }

  @Test
  @TeamContainers
  @WireMockStub(path = "/own", status = 201)
  void shouldAddTheStubsOfTheTestToTheOnesOfTheTeam() throws IOException, InterruptedException {
    assertEquals(200, statusOf("/team"));
    assertEquals(503, statusOf("/team/closed"));
    assertEquals(201, statusOf("/own"));
  }

  @Test
  @EnableRedis(image = "redis:8.0.2")
  @TeamContainers
  void shouldPreferTheVersionThatTheTestNames() {
    assertRedisRuns("redis:8.0.2");
  }

  @Test
  @TeamContainers
  void shouldRunTheVersionOfTheTeam() {
    assertRedisRuns("redis:7.4.1");
  }
}
