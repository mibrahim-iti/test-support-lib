package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import com.github.tomakehurst.wiremock.client.WireMock;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;

/**
 * The client of WireMock points at the container without any configuration, so a test can stub a body and check how often it was asked for.
 */
@SpringBootTest
@EnableWireMock
class RicherStubsIntegrationTest {
  @Value("${wiremock.server.base-url}")
  private String baseUrl;

  @Test
  void shouldAnswerWithABody() throws IOException, InterruptedException {
    WireMock.stubFor(WireMock.get("/api/orders/1").willReturn(WireMock.okJson("{\"id\": 1, \"state\": \"new\"}")));

    HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/orders/1")).build();
    HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

    assertEquals("{\"id\": 1, \"state\": \"new\"}", response.body());
    WireMock.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/api/orders/1")));
  }
}
