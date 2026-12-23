package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.ContainerProperties;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

@SpringBootTest
@EnableTestContainers({ContainerType.ARTEMIS, ContainerType.DYNAMODB, ContainerType.POSTGRES, ContainerType.WIREMOCK, ContainerType.SQS})
class ContainersIntegrationTest {
  @Autowired
  private Environment environment;

  @Test
  void shouldAnnounceArtemisUnderTheNamesSpringBootReads() {
    Map<String, String> properties = ContainerProperties.of(ContainerType.ARTEMIS);

    assertEquals(Set.of("spring.artemis.mode", "spring.artemis.broker-url", "spring.artemis.user", "spring.artemis.password", "spring.artemis.host",
        "spring.artemis.port"), properties.keySet());
    assertEquals("native", properties.get("spring.artemis.mode"));
    assertEquals(ContainerRegistry.getArtemis().getBrokerUrl(), properties.get("spring.artemis.broker-url"));
    assertReachesSystemAndSpring(properties);
  }

  @Test
  void shouldAnnouncePostgresUnderTheNamesSpringBootReads() {
    Map<String, String> properties = ContainerProperties.of(ContainerType.POSTGRES);

    assertEquals(Set.of("spring.datasource.url", "spring.datasource.username", "spring.datasource.password"), properties.keySet());
    assertEquals(ContainerRegistry.getPostgres().getJdbcUrl(), properties.get("spring.datasource.url"));
    assertReachesSystemAndSpring(properties);
  }

  @Test
  void shouldAnnounceWireMockUnderItsTwoNames() {
    Map<String, String> properties = ContainerProperties.of(ContainerType.WIREMOCK);

    assertEquals(Set.of("wiremock.server.port", "wiremock.server.base-url"), properties.keySet());
    assertEquals(ContainerRegistry.getWireMock().getBaseUrl(), properties.get("wiremock.server.base-url"));
    assertReachesSystemAndSpring(properties);
  }

  @Test
  void shouldStartAllContainers() {
    assertNotNull(ContainerRegistry.getSqs());
    assertNotNull(ContainerRegistry.getArtemis());
    assertNotNull(ContainerRegistry.getDynamoDb());
    assertNotNull(ContainerRegistry.getPostgres());
    assertNotNull(ContainerRegistry.getWireMock());
  }

  private void assertReachesSystemAndSpring(Map<String, String> properties) {
    properties.forEach((name, value) -> {
      assertEquals(value, System.getProperty(name), name);
      assertEquals(value, environment.getProperty(name), name);
    });
  }
}
