package io.github.mibrahimiti.containers.internal.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.core.env.Environment;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.support.Assert;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The addresses that an application can have besides the ones the library sets, see {@link ContainerProperties}. Spring Boot prefers them, so a test would
 * work with the server they name while its container stands idle.
 */
public final class ApplicationAddresses {
  private static final Names OF_A_DATABASE =
      new Names("spring.datasource.url", List.of("spring.datasource.hikari.jdbc-url", "spring.flyway.url", "spring.liquibase.url", "spring.r2dbc.url"));
  private static final Names OF_KAFKA = new Names("spring.kafka.bootstrap-servers",
      List.of("spring.kafka.consumer.bootstrap-servers", "spring.kafka.producer.bootstrap-servers", "spring.kafka.streams.bootstrap-servers"));
  // The library replaces the URL itself. It is here for a URL that was added after that, for example by @DynamicPropertySource
  private static final Names OF_REDIS = new Names("spring.data.redis.host and spring.data.redis.port", List.of(ContainerProperties.REDIS_URL,
      "spring.data.redis.cluster.nodes", "spring.data.redis.masterreplica.nodes", "spring.data.redis.sentinel.nodes"));
  private static final Map<ContainerType, Names> NAMES = Map.of(ContainerType.KAFKA, OF_KAFKA, ContainerType.MARIADB, OF_A_DATABASE, ContainerType.MYSQL,
      OF_A_DATABASE, ContainerType.POSTGRES, OF_A_DATABASE, ContainerType.REDIS, OF_REDIS, ContainerType.VALKEY, OF_REDIS);
  // Names the properties and not their values, because a URL can contain a password
  private static final String OTHER_SERVER = """
      The application would not use the %s container but the server in %s, and the test could change data there. Remove the property for the test, or let it \
      lead to the container, whose address is in %s. If the test really needs the other server, set %s=false\
      """;

  private ApplicationAddresses() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Fails when the application would connect to another server than the container of the test. It has to be called when every property source is in place.
   *
   * @param containerTypes the types the application context is built for
   * @throws IllegalStateException with the names of the properties, unless {@link LibrarySettings#CHECK_ADDRESSES} is {@code false}
   */
  public static void rejectOtherServers(Environment environment, Set<ContainerType> containerTypes) {
    Assert.notNull(environment, "environment must not be null");
    Assert.notNull(containerTypes, "containerTypes must not be null");

    if (!LibrarySettings.checksAddresses(environment)) {
      return;
    }
    for (ContainerType containerType : containerTypes) {
      Names names = NAMES.get(containerType);
      if (names != null && ContainerRegistry.isEnabled(containerType)) {
        rejectOtherServers(environment, containerType, names);
      }
    }
  }

  /**
   * The value of a property, or the elements of a list with commas between them. Empty for a value with a placeholder that nothing resolves: it names no
   * server, and an application that needs it says so itself.
   */
  static Optional<String> valueOf(String property, Environment environment) {
    Assert.notNull(property, "property must not be null");
    Assert.notNull(environment, "environment must not be null");

    try {
      return Optional.ofNullable(environment.getProperty(property)).or(() -> elementsOf(property, environment)).filter(value -> !value.isBlank());
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  private static Optional<String> elementsOf(String property, Environment environment) {
    List<String> elements = new ArrayList<>();
    String element = environment.getProperty("%s[0]".formatted(property));
    while (element != null) {
      elements.add(element);
      element = environment.getProperty("%s[%d]".formatted(property, elements.size()));
    }
    return elements.isEmpty() ? Optional.empty() : Optional.of(String.join(",", elements));
  }

  /**
   * Whether the feature with the address is off, such as Flyway with {@code spring.flyway.enabled=false}. Nothing connects to the address then.
   */
  private static boolean isSwitchedOff(String property, Environment environment) {
    String feature = property.substring(0, property.lastIndexOf('.'));
    return valueOf("%s.enabled".formatted(feature), environment).filter("false"::equalsIgnoreCase).isPresent();
  }

  private static boolean leadsTo(GenericContainer<?> container, String value) {
    return container.getExposedPorts().stream()
        .map(port -> "%s:%d".formatted(container.getHost(), container.getMappedPort(port)))
        // Without the end, the address with port 3276 would be found in the one with port 32768
        .anyMatch(address -> Pattern.compile("%s(?!\\d)".formatted(Pattern.quote(address))).matcher(value).find());
  }

  private static void rejectOtherServers(Environment environment, ContainerType containerType, Names names) {
    GenericContainer<?> container = ContainerRegistry.get(containerType);
    List<String> others = names.ofTheApplication().stream()
        .filter(property -> valueOf(property, environment).filter(value -> !leadsTo(container, value)).isPresent())
        .filter(property -> !isSwitchedOff(property, environment))
        .toList();
    if (!others.isEmpty()) {
      throw new IllegalStateException(
          OTHER_SERVER.formatted(containerType, String.join(" and ", others), names.ofTheLibrary(), LibrarySettings.CHECK_ADDRESSES));
    }
  }

  /**
   * @param ofTheLibrary     where the library puts the address of the container
   * @param ofTheApplication the properties that win over it
   */
  private record Names(String ofTheLibrary, List<String> ofTheApplication) {
  }
}
