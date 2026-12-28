package io.github.mibrahimiti.loadtest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.JdbcDatabaseContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kms.KmsClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.sfn.SfnClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sts.StsClient;

/**
 * The checks every scenario runs: it sees exactly the containers it asked for, they answer, and their properties are there and nobody else's.
 */
public final class Probe {
  private static final int ARTEMIS_PORT = 61616;
  private static final Set<ContainerType> DATABASES = EnumSet.of(ContainerType.MARIADB, ContainerType.MYSQL, ContainerType.POSTGRES);
  private static final int KAFKA_PORT = 9092;
  private static final int REDIS_PORT = 6379;
  // The paths that the scenarios which ran so far have stubbed in WireMock
  private static final Set<String> stubbedPaths = new LinkedHashSet<>();

  private Probe() {
  }

  /**
   * The status the WireMock container answers with for the given path.
   */
  public static int status(String path) {
    try {
      HttpURLConnection connection = (HttpURLConnection) URI.create(ContainerRegistry.getWireMock().getBaseUrl() + path).toURL().openConnection();
      return connection.getResponseCode();
    } catch (IOException e) {
      throw new AssertionError("WireMock does not answer for " + path, e);
    }
  }

  /**
   * Checks that WireMock answers with the stub of the scenario and knows no stub of a scenario that ran before. With kept containers the scenarios share one
   * WireMock container, so a stub that the library did not remove answers here.
   *
   * @param path the path the scenario has stubbed on its class
   */
  public static void verifyOnlyTheStubOf(String path) {
    assertEquals(201, status(path), "The stub of the class does not answer");
    for (String earlier : stubbedPaths) {
      if (!earlier.equals(path)) {
        assertEquals(404, status(earlier), "WireMock still answers for the stub of an earlier scenario: " + earlier);
      }
    }
    stubbedPaths.add(path);
  }

  /**
   * @param expected   the container types the scenario asked for
   * @param mayAlsoRun types that a nested class of the scenario adds. Whether they run already depends on the order of the nested classes, so they are not
   *                   checked
   */
  public static void verify(Set<ContainerType> expected, Set<ContainerType> mayAlsoRun) {
    for (ContainerType type : ContainerType.values()) {
      String property = propertyOf(type);
      if (expected.contains(type)) {
        assertTrue(ContainerRegistry.isEnabled(type), type + " is not enabled");
        assertTrue(ContainerRegistry.get(type).isRunning(), type + " does not run");
        assertNotNull(System.getProperty(property), property + " is not set");
        call(type);
      } else if (!mayAlsoRun.contains(type)) {
        assertFalse(ContainerRegistry.isEnabled(type), type + " is enabled although nobody asked for it");
        if (!sharesItsProperty(type, expected, mayAlsoRun)) {
          assertNull(System.getProperty(property), property + " is left over");
        }
      }
    }
    Seen.sample();
  }

  /**
   * The checks of {@link #verify(Set, Set)}, and that the application context holds the addresses of the containers that run now.
   */
  public static void verifySpring(ApplicationContext context, Set<ContainerType> expected, Set<ContainerType> mayAlsoRun) {
    verify(expected, mayAlsoRun);

    Environment environment = context.getEnvironment();
    for (ContainerType type : ContainerType.values()) {
      String property = propertyOf(type);
      if (expected.contains(type)) {
        assertEquals(System.getProperty(property), environment.getProperty(property), "The application context holds another address for " + type);
      } else if (!mayAlsoRun.contains(type) && !sharesItsProperty(type, expected, mayAlsoRun)) {
        assertNull(environment.getProperty(property), "The application context knows %s although nobody asked for %s".formatted(property, type));
      }
    }
    if (DATABASES.stream().anyMatch(expected::contains)) {
      // A context that was built for a container that has stopped fails here
      assertEquals(1, context.getBean(JdbcTemplate.class).queryForObject("select 1", Integer.class));
    }
    Seen.context(context);
  }

  private static void call(ContainerType type) {
    try {
      switch (type) {
        case ARTEMIS -> connect(ContainerRegistry.getArtemis(), ARTEMIS_PORT);
        case EVENTBRIDGE -> {
          try (EventBridgeClient eventBridge = EventBridgeClient.builder().endpointOverride(ContainerRegistry.getEventBridge().getEndpoint()).build()) {
            eventBridge.listEventBuses(request -> request.limit(1));
          }
        }
        case KAFKA -> connect(ContainerRegistry.getKafka(), KAFKA_PORT);
        case KINESIS -> {
          try (KinesisClient kinesis = KinesisClient.builder().endpointOverride(ContainerRegistry.getKinesis().getEndpoint()).build()) {
            kinesis.listStreams();
          }
        }
        case KMS -> {
          try (KmsClient kms = KmsClient.builder().endpointOverride(ContainerRegistry.getKms().getEndpoint()).build()) {
            kms.listKeys();
          }
        }
        case MARIADB -> selectOne(ContainerRegistry.getMariaDb());
        case MYSQL -> selectOne(ContainerRegistry.getMySql());
        case POSTGRES -> selectOne(ContainerRegistry.getPostgres());
        case REDIS, VALKEY -> ping(ContainerRegistry.get(type));
        case S3 -> {
          try (S3Client s3 = S3Client.builder().endpointOverride(ContainerRegistry.getS3().getEndpoint()).forcePathStyle(true).build()) {
            s3.listBuckets();
          }
        }
        case SQS -> {
          try (SqsClient sqs = SqsClient.builder().endpointOverride(ContainerRegistry.getSqs().getEndpoint()).build()) {
            sqs.listQueues();
          }
        }
        case STEP_FUNCTIONS -> {
          try (SfnClient stepFunctions = SfnClient.builder().endpointOverride(ContainerRegistry.getStepFunctions().getEndpoint()).build()) {
            stepFunctions.listStateMachines();
          }
        }
        case STS -> {
          try (StsClient sts = StsClient.builder().endpointOverride(ContainerRegistry.getSts().getEndpoint()).build()) {
            sts.getCallerIdentity();
          }
        }
        case WIREMOCK -> assertEquals(200, status("/__admin/mappings"));
        default -> {
          // The other AWS services are served by the same emulator as the ones above
        }
      }
    } catch (IOException | SQLException | RuntimeException e) {
      throw new AssertionError(type + " does not answer", e);
    }
  }

  private static void connect(GenericContainer<?> container, int port) throws IOException {
    try (Socket socket = new Socket(container.getHost(), container.getMappedPort(port))) {
      assertTrue(socket.isConnected());
    }
  }

  private static void ping(GenericContainer<?> container) throws IOException {
    try (Socket socket = new Socket(container.getHost(), container.getMappedPort(REDIS_PORT))) {
      socket.setSoTimeout(5_000);
      socket.getOutputStream().write("PING\r\n".getBytes(StandardCharsets.US_ASCII));
      socket.getOutputStream().flush();
      assertEquals("+PONG", new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII)).readLine());
    }
  }

  /**
   * A property that only this container type sets, so its absence shows that the type is not announced.
   */
  private static String propertyOf(ContainerType type) {
    if (type.isAwsService()) {
      return type.getName() + ".endpoint";
    }
    return switch (type) {
      case ARTEMIS -> "spring.artemis.broker-url";
      case KAFKA -> "spring.kafka.bootstrap-servers";
      case MARIADB, MYSQL, POSTGRES -> "spring.datasource.url";
      case REDIS, VALKEY -> "spring.data.redis.port";
      case WIREMOCK -> "wiremock.server.base-url";
      default -> throw new IllegalArgumentException("No property is known for " + type);
    };
  }

  private static void selectOne(JdbcDatabaseContainer<?> database) throws SQLException {
    try (Connection connection = DriverManager.getConnection(database.getJdbcUrl(), database.getUsername(), database.getPassword());
        Statement statement = connection.createStatement();
        ResultSet result = statement.executeQuery("select 1")) {
      assertTrue(result.next());
    }
  }

  /**
   * Whether another type of the same group is there: Redis and Valkey have the same properties, and so have the databases.
   */
  private static boolean sharesItsProperty(ContainerType type, Set<ContainerType> expected, Set<ContainerType> mayAlsoRun) {
    return Stream.of(EnumSet.of(ContainerType.REDIS, ContainerType.VALKEY), DATABASES)
        .filter(group -> group.contains(type))
        .flatMap(Set::stream)
        .anyMatch(other -> expected.contains(other) || mayAlsoRun.contains(other));
  }
}
