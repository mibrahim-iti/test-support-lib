package com.testing.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.testing.containers.annotations.EnablePostgresOnlyTest;
import com.testing.containers.annotations.EnableWireMockOnlyTest;
import com.testing.containers.annotations.WireMockConfig;

/**
 * Two shortcut annotations start both containers. The tests are grouped in nested classes, which all use the containers and the application context of the
 * outer class.
 */
@SpringBootTest
@EnablePostgresOnlyTest
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/greeting")
class NestedClassesIntegrationTest {
  @Value("${wiremock.server.base-url}")
  private String baseUrl;
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Nested
  class TheDatabase {
    @Test
    void shouldAnswerAQuery() {
      assertEquals(1, jdbcTemplate.queryForObject("select 1", Integer.class));
    }
  }

  @Nested
  class TheRemoteService {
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
    }
  }
}
