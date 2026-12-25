package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.MergedContextConfiguration;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.customizers.TestContainersContextCustomizerFactory;
import io.github.mibrahimiti.containers.internal.services.ApplicationAddresses;
import io.github.mibrahimiti.containers.internal.services.ContainerProperties;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * An application can name a server in a property that Spring Boot prefers to the ones of the library. A test must not work with that server unnoticed.
 */
@EnableTestContainers({ContainerType.KAFKA, ContainerType.POSTGRES, ContainerType.REDIS})
class ApplicationAddressesIntegrationTest {
  private static final String CONSUMER_SERVERS = "spring.kafka.consumer.bootstrap-servers";
  private static final String FLYWAY_URL = "spring.flyway.url";
  private static final String REDIS_URL = "spring.data.redis.url";
  private static final String SHARED_SERVER = "shared.example.com:9092";
  private static final Set<ContainerType> TYPES = Set.of(ContainerType.KAFKA, ContainerType.POSTGRES, ContainerType.REDIS);

  private static void assertAccepted(MockEnvironment environment) {
    assertDoesNotThrow(() -> ApplicationAddresses.rejectOtherServers(environment, TYPES));
  }

  private static String assertRejected(MockEnvironment environment) {
    return assertThrowsExactly(IllegalStateException.class, () -> ApplicationAddresses.rejectOtherServers(environment, TYPES)).getMessage();
  }

  /**
   * An application context as Spring prepares it for this test class, with one property of the application.
   */
  private static GenericApplicationContext contextWith(String property, String value) {
    GenericApplicationContext context = new GenericApplicationContext();
    context.getEnvironment().getPropertySources().addLast(new MapPropertySource("application", Map.of(property, value)));
    Class<?> testClass = ApplicationAddressesIntegrationTest.class;
    ContextCustomizer customizer = new TestContainersContextCustomizerFactory().createContextCustomizer(testClass, List.of());
    customizer.customizeContext(context, new MergedContextConfiguration(testClass, new String[0], new Class<?>[0], new String[0], null));
    return context;
  }

  @Test
  void shouldAcceptAFeatureThatIsSwitchedOff() {
    MockEnvironment environment = new MockEnvironment().withProperty(FLYWAY_URL, "jdbc:postgresql://shared.example.com/orders");
    assertRejected(environment);

    assertAccepted(environment.withProperty("spring.flyway.enabled", "false"));
  }

  @Test
  void shouldAcceptAnAddressThatLeadsToTheContainer() {
    assertAccepted(new MockEnvironment().withProperty(CONSUMER_SERVERS, ContainerRegistry.getKafka().getBootstrapServers())
        .withProperty(FLYWAY_URL, "%s&currentSchema=orders".formatted(ContainerRegistry.getPostgres().getJdbcUrl())));
  }

  @Test
  void shouldAcceptAnotherServerWhenTheTestAsksForIt() {
    assertAccepted(new MockEnvironment().withProperty(CONSUMER_SERVERS, SHARED_SERVER).withProperty(LibrarySettings.CHECK_ADDRESSES, "false"));
  }

  @Test
  void shouldAcceptAValueThatNamesNoServer() {
    assertAccepted(new MockEnvironment().withProperty(CONSUMER_SERVERS, "${NOBODY_SETS_THIS}").withProperty(FLYWAY_URL, ""));
  }

  @Test
  void shouldAcceptOtherServersOfTypesThatAreNotEnabled() {
    MockEnvironment environment = new MockEnvironment().withProperty(CONSUMER_SERVERS, SHARED_SERVER);

    assertDoesNotThrow(() -> ApplicationAddresses.rejectOtherServers(environment, Set.of(ContainerType.POSTGRES, ContainerType.SQS)));
  }

  @Test
  void shouldFailTheApplicationContextBeforeItConnects() {
    try (GenericApplicationContext context = contextWith(CONSUMER_SERVERS, SHARED_SERVER)) {
      IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, context::refresh);

      assertTrue(failure.getMessage().contains(CONSUMER_SERVERS), failure.getMessage());
    }
  }

  @Test
  void shouldGiveNoRedisUrlToAnApplicationWithoutOne() {
    // With a URL, Spring Boot would no longer look at spring.data.redis.database
    assertFalse(ContainerProperties.of(ContainerType.REDIS, new MockEnvironment()).containsKey(REDIS_URL));
  }

  @Test
  void shouldNotShowTheValueBecauseItCanContainAPassword() {
    String message = assertRejected(new MockEnvironment().withProperty(FLYWAY_URL, "jdbc:postgresql://shared.example.com/orders?password=secret"));

    assertTrue(message.contains(FLYWAY_URL), message);
    assertTrue(message.contains("spring.datasource.url"), message);
    assertTrue(message.contains(LibrarySettings.CHECK_ADDRESSES), message);
    assertFalse(message.contains("secret"), message);
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "spring.data.redis.cluster.nodes", "spring.data.redis.masterreplica.nodes", "spring.data.redis.sentinel.nodes", REDIS_URL,
      "spring.datasource.hikari.jdbc-url", FLYWAY_URL, "spring.liquibase.url", "spring.r2dbc.url",
      CONSUMER_SERVERS, "spring.kafka.producer.bootstrap-servers", "spring.kafka.streams.bootstrap-servers"
  })
  void shouldRejectAnotherServer(String property) {
    String message = assertRejected(new MockEnvironment().withProperty(property, SHARED_SERVER));

    assertTrue(message.contains(property), message);
  }

  @Test
  void shouldRejectAnotherServerInAList() {
    MockEnvironment environment = new MockEnvironment().withProperty("%s[0]".formatted(CONSUMER_SERVERS), SHARED_SERVER)
        .withProperty("%s[1]".formatted(CONSUMER_SERVERS), "other.example.com:9092");

    assertTrue(assertRejected(environment).contains(CONSUMER_SERVERS));
  }

  @Test
  void shouldRejectAPortThatOnlyStartsLikeTheOneOfTheContainer() {
    assertRejected(new MockEnvironment().withProperty(CONSUMER_SERVERS, "%s1".formatted(ContainerRegistry.getKafka().getBootstrapServers())));
  }

  @ParameterizedTest
  @CsvSource({
      "redis://shared.example.com:6379, ''",
      "redis://shared.example.com:6379/, ''",
      "redis://user:secret@shared.example.com:6379/2, /2",
      "rediss://shared.example.com:6379/15?timeout=5s, /15",
      "${NOBODY_SETS_THIS}, ''"
  })
  void shouldReplaceTheRedisUrlOfTheApplicationAndKeepItsDatabase(String url, String database) {
    GenericContainer<?> redis = ContainerRegistry.getRedis();

    try (GenericApplicationContext context = contextWith(REDIS_URL, url)) {
      context.refresh();

      assertEquals("redis://%s:%d%s".formatted(redis.getHost(), redis.getFirstMappedPort(), database), context.getEnvironment().getProperty(REDIS_URL));
    }
  }
}
