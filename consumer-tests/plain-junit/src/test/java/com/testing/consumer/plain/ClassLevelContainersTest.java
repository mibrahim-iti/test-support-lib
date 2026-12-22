package com.testing.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.exceptions.ContainerNotEnabledException;
import com.testing.containers.registry.ContainerRegistry;

import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;

/**
 * Without Spring, the test takes the address of each container from the registry and talks to it with a plain client.
 */
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS, ContainerType.WIREMOCK})
@WireMockConfig(path = "/api/greeting")
class ClassLevelContainersTest {
  @Test
  void postgresShouldAnswerAQuery() throws SQLException {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();

    try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        Statement statement = connection.createStatement();
        ResultSet result = statement.executeQuery("select 1")) {
      assertTrue(result.next());
      assertEquals(1, result.getInt(1));
    }
  }

  @Test
  void shouldNotStartAContainerThatWasNotAskedFor() {
    assertThrowsExactly(ContainerNotEnabledException.class, ContainerRegistry::getArtemis);
  }

  @Test
  void sqsShouldDeliverAMessage() {
    // The client takes the credentials and the region from the system properties that the library sets
    try (SqsClient sqs = SqsClient.builder().endpointOverride(ContainerRegistry.getSqs().getEndpoint()).build()) {
      String queueUrl = sqs.createQueue(request -> request.queueName("orders")).queueUrl();
      sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("order 1"));

      List<Message> messages = sqs.receiveMessage(request -> request.queueUrl(queueUrl).waitTimeSeconds(5)).messages();

      assertEquals(1, messages.size());
      assertEquals("order 1", messages.get(0).body());
    }
  }

  @Test
  @WireMockConfig(path = "/api/greeting", status = 500)
  void wireMockShouldAnswerAsTheMethodAsksForThatMethodOnly() throws IOException, InterruptedException {
    HttpRequest request = HttpRequest.newBuilder(URI.create(ContainerRegistry.getWireMock().getBaseUrl() + "/api/greeting")).build();

    try (HttpClient client = HttpClient.newHttpClient()) {
      assertEquals(500, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
    }
  }

  @Test
  void wireMockShouldAnswerTheStubbedPath() throws IOException, InterruptedException {
    HttpRequest request = HttpRequest.newBuilder(URI.create(ContainerRegistry.getWireMock().getBaseUrl() + "/api/greeting")).build();

    try (HttpClient client = HttpClient.newHttpClient()) {
      assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
    }
  }
}
