package com.testing.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.annotations.WireMockConfig;

/**
 * The application reads the address of the WireMock container from a property, the way it would read the address of a remote service.
 */
@SpringBootTest
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/greeting")
@WireMockConfig(path = "/api/missing", status = 404)
class WireMockIntegrationTest {
  @Value("${wiremock.server.base-url}")
  private String baseUrl;

  private int statusOf(String path) throws IOException, InterruptedException {
    HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path)).build();
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
  }

  @Test
  @WireMockConfig(path = "/api/greeting", status = 500)
  void shouldAnswerWithTheStatusOfTheMethodForThatMethodOnly() throws IOException, InterruptedException {
    assertEquals(500, statusOf("/api/greeting"));
  }

  @Test
  void shouldAnswerWithTheStubbedStatus() throws IOException, InterruptedException {
    assertEquals(200, statusOf("/api/greeting"));
    assertEquals(404, statusOf("/api/missing"));
  }
}
