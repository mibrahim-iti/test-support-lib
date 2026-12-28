package io.github.mibrahimiti.containers.internal.services;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.core.env.Environment;
import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.kafka.KafkaContainer;

import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.common.WireMockContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.support.Assert;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The properties that point an application at a running container. This is the only place that knows the property names: the system properties and the
 * properties of a Spring context are both taken from here, so the two can not drift apart.
 */
public final class ContainerProperties {
  private static final int ARTEMIS_PORT = 61616;
  private static final String AWS_ACCESS_KEY = "aws.accessKeyId";
  private static final String AWS_REGION = "aws.region";
  private static final String AWS_SECRET_KEY = "aws.secretAccessKey";
  private static final String AWS_SECRET_KEY_OF_VERSION_1 = "aws.secretKey";
  // The number of the database in a URL such as redis://user:password@server:6379/2
  private static final Pattern REDIS_DATABASE = Pattern.compile("[^/]+//[^/]+(/\\d+)");
  private static final int REDIS_PORT = 6379;
  static final String REDIS_URL = "spring.data.redis.url";

  private ContainerProperties() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The system properties that a client reads again while it works, and not only when the application starts. An AWS client looks for its credentials with
   * every request, so an application that outlives its test class still needs them. They hold no address, only the test values of the emulator.
   */
  public static Set<String> namesThatClientsReadLater() {
    return Set.of(AWS_ACCESS_KEY, AWS_REGION, AWS_SECRET_KEY, AWS_SECRET_KEY_OF_VERSION_1);
  }

  /**
   * @param containerType a type whose container is registered and running
   * @return the property names and their values, in a stable order
   */
  public static Map<String, String> of(ContainerType containerType) {
    Assert.notNull(containerType, "containerType must not be null");

    Map<String, String> properties = new LinkedHashMap<>();
    if (containerType.isAwsService()) {
      addAwsService(properties, containerType, ContainerRegistry.getAwsEmulator(containerType));
      return properties;
    }

    switch (containerType) {
      case ARTEMIS -> addArtemis(properties, ContainerRegistry.getArtemis());
      case KAFKA -> addKafka(properties, ContainerRegistry.getKafka());
      case MARIADB -> addDatabase(properties, ContainerRegistry.getMariaDb());
      case MYSQL -> addDatabase(properties, ContainerRegistry.getMySql());
      case POSTGRES -> addDatabase(properties, ContainerRegistry.getPostgres());
      case REDIS, VALKEY -> addRedis(properties, ContainerRegistry.get(containerType));
      case WIREMOCK -> addWireMock(properties, ContainerRegistry.getWireMock());
      default -> throw new IllegalArgumentException("No properties are known for " + containerType);
    }
    return properties;
  }

  /**
   * The properties for an application context. An application that has a URL for Redis gets one that leads to the container, because Spring Boot does not look
   * at host and port then. Without a URL of its own it gets none: Spring Boot would no longer look at {@code spring.data.redis.database} either.
   *
   * @param containerType a type whose container is registered and running
   * @param environment   the configuration of the application
   * @return the property names and their values, in a stable order
   */
  public static Map<String, String> of(ContainerType containerType, Environment environment) {
    Assert.notNull(containerType, "containerType must not be null");
    Assert.notNull(environment, "environment must not be null");

    Map<String, String> properties = of(containerType);
    boolean isRedis = containerType == ContainerType.REDIS || containerType == ContainerType.VALKEY;
    if (isRedis && environment.containsProperty(REDIS_URL)) {
      GenericContainer<?> container = ContainerRegistry.get(containerType);
      String database = ApplicationAddresses.valueOf(REDIS_URL, environment).map(ContainerProperties::databaseOf).orElse("");
      properties.put(REDIS_URL, "redis://%s:%d%s".formatted(container.getHost(), container.getMappedPort(REDIS_PORT), database));
    }
    return properties;
  }

  private static void addArtemis(Map<String, String> properties, ArtemisContainer container) {
    properties.put("spring.artemis.mode", "native");
    properties.put("spring.artemis.broker-url", container.getBrokerUrl());
    properties.put("spring.artemis.user", container.getUser());
    properties.put("spring.artemis.password", container.getPassword());
    // Spring Boot 3 reads the broker URL; host and port stay for applications that read them in their own configuration
    properties.put("spring.artemis.host", container.getHost());
    properties.put("spring.artemis.port", String.valueOf(container.getMappedPort(ARTEMIS_PORT)));
  }

  private static void addAwsService(Map<String, String> properties, ContainerType awsService, AwsEmulatorContainer container) {
    String endpoint = container.getEndpoint().toString();
    String name = awsService.getName();
    properties.put("spring.cloud.aws." + name + ".endpoint", endpoint);
    properties.put(name + ".endpoint", endpoint);
    properties.put(name + ".region", container.getRegion());
    if (awsService == ContainerType.S3) {
      // The address of the emulator has no room for the bucket name, so the bucket goes into the path
      properties.put("spring.cloud.aws.s3.path-style-access-enabled", "true");
    }

    // Spring Cloud AWS reads these three
    properties.put("spring.cloud.aws.credentials.access-key", container.getAccessKey());
    properties.put("spring.cloud.aws.credentials.secret-key", container.getSecretKey());
    properties.put("spring.cloud.aws.region.static", container.getRegion());
    // An AWS client that is built without Spring Cloud AWS reads these: version 2 of the AWS SDK the secret access key, version 1 the secret key
    properties.put(AWS_ACCESS_KEY, container.getAccessKey());
    properties.put(AWS_SECRET_KEY, container.getSecretKey());
    properties.put(AWS_SECRET_KEY_OF_VERSION_1, container.getSecretKey());
    properties.put(AWS_REGION, container.getRegion());
  }

  private static void addDatabase(Map<String, String> properties, JdbcDatabaseContainer<?> container) {
    properties.put("spring.datasource.url", container.getJdbcUrl());
    properties.put("spring.datasource.username", container.getUsername());
    properties.put("spring.datasource.password", container.getPassword());
  }

  private static void addKafka(Map<String, String> properties, KafkaContainer container) {
    // Nothing else, such as the offset reset: a system property wins over the configuration of the application and would hide what it really does
    properties.put("spring.kafka.bootstrap-servers", container.getBootstrapServers());
  }

  private static void addRedis(Map<String, String> properties, GenericContainer<?> container) {
    properties.put("spring.data.redis.host", container.getHost());
    properties.put("spring.data.redis.port", String.valueOf(container.getMappedPort(REDIS_PORT)));
  }

  private static void addWireMock(Map<String, String> properties, WireMockContainer container) {
    properties.put("wiremock.server.port", String.valueOf(container.getPort()));
    properties.put("wiremock.server.base-url", container.getBaseUrl());
  }

  private static String databaseOf(String redisUrl) {
    Matcher matcher = REDIS_DATABASE.matcher(redisUrl);
    return matcher.lookingAt() ? matcher.group(1) : "";
  }
}
