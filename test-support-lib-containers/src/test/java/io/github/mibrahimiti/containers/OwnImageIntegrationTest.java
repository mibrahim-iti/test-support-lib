package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import io.github.mibrahimiti.containers.annotations.aws.EnableKms;
import io.github.mibrahimiti.containers.annotations.aws.EnableS3;
import io.github.mibrahimiti.containers.annotations.aws.EnableSqs;
import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;
import io.github.mibrahimiti.containers.annotations.database.EnableMariaDb;
import io.github.mibrahimiti.containers.annotations.database.EnableMySql;
import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.messaging.EnableKafkaContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.KeepContainers;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The image of a container can come from the annotation of the test or from the setting of the project. The setting is a system property here.
 */
class OwnImageIntegrationTest {
  private static final String ARTEMIS_SETTING = "test-support-lib.images.artemis";
  private static final String SETTING = "test-support-lib.images.postgres";

  private static void assertPostgresRuns(String image) {
    assertRuns(image, ContainerRegistry.getPostgres());
  }

  private static void assertRuns(String image, GenericContainer<?> container) {
    assertTrue(container.isRunning());
    assertTrue(container.getDockerImageName().endsWith(image), container.getDockerImageName());
  }

  @Test
  void shouldLeaveTheContainerInUseWhenANestedClassNamesNoImage() {
    DockerContainersManager.init(Older.class);
    PostgreSQLContainer container = ContainerRegistry.getPostgres();

    DockerContainersManager.init(WithoutImage.class);

    assertSame(container, ContainerRegistry.getPostgres());
  }

  @Test
  void shouldRejectAnImageThatOnlySpringSees() {
    Set<ContainerType> types = EnumSet.of(ContainerType.POSTGRES);
    MockEnvironment environment = new MockEnvironment().withProperty(SETTING, "postgres:17.5-alpine");
    DockerContainersManager.init(Older.class);

    IllegalStateException failure =
        assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.rejectOtherImagesOf(environment, types, Set.of()));

    assertTrue(failure.getMessage().contains("postgres:17.5-alpine"), failure.getMessage());
    // The annotation wins over the configuration, so the difference is wanted then
    assertDoesNotThrow(() -> DockerContainersManager.rejectOtherImagesOf(environment, types, types));
    assertDoesNotThrow(() -> DockerContainersManager.rejectOtherImagesOf(new MockEnvironment(), types, Set.of()));
  }

  @Test
  void shouldRejectAnotherImageForAContainerInUse() {
    DockerContainersManager.init(Older.class);

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.init(Newer.class));

    assertTrue(failure.getMessage().contains("postgres:15.10-alpine"), failure.getMessage());
    assertPostgresRuns("postgres:15.10-alpine");
  }

  @Test
  void shouldRejectAnotherImageForTheEmulatorInUse() {
    DockerContainersManager.init(ManyImages.class);

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> DockerContainersManager.init(NewerEmulator.class));

    assertTrue(failure.getMessage().contains("floci/floci:2.4.0"), failure.getMessage());
    assertFalse(ContainerRegistry.isEnabled(ContainerType.KMS));
  }

  @Test
  void shouldReplaceAKeptContainerThatRunsAnotherImage() {
    DockerContainersManager.init(Older.class);
    PostgreSQLContainer older = ContainerRegistry.getPostgres();
    DockerContainersManager.endUse(KeepContainers.YES);

    DockerContainersManager.init(Older.class);
    assertSame(older, ContainerRegistry.getPostgres());
    DockerContainersManager.endUse(KeepContainers.YES);

    DockerContainersManager.init(Newer.class);
    assertNotSame(older, ContainerRegistry.getPostgres());
    assertFalse(older.isRunning());
    assertPostgresRuns("postgres:17.5-alpine");
  }

  /**
   * A project can have set the image from before Artemis got its new name.
   */
  @Test
  void shouldRunAnArtemisWithTheOldNameOfTheImage() {
    System.setProperty(ARTEMIS_SETTING, "apache/activemq-artemis:2.44.0");

    DockerContainersManager.init(EnumSet.of(ContainerType.ARTEMIS));

    assertRuns("activemq-artemis:2.44.0", ContainerRegistry.getArtemis());
  }

  @Test
  void shouldRunAnotherVersionOfMariaDb() {
    DockerContainersManager.init(OlderMariaDb.class);

    assertRuns("mariadb:11.8.10", ContainerRegistry.getMariaDb());
  }

  @Test
  void shouldRunAnotherVersionOfMySql() {
    DockerContainersManager.init(OlderMySql.class);

    assertRuns("mysql:8.4.13", ContainerRegistry.getMySql());
  }

  @Test
  void shouldRunTheImagesOfTheAnnotations() {
    DockerContainersManager.init(ManyImages.class);

    assertRuns("apache/kafka:4.3.2", ContainerRegistry.getKafka());
    assertRuns("redis:7.4.1", ContainerRegistry.getRedis());
    assertRuns("wiremock/wiremock:3.13.2", ContainerRegistry.getWireMock());
    // The annotation of S3 names no image, and the emulator is the same one
    assertRuns("floci/floci:2.4.0", ContainerRegistry.getS3());
    assertSame(ContainerRegistry.getS3(), ContainerRegistry.getSqs());
  }

  @Test
  void shouldRunTheImageOfTheProjectUnlessTheAnnotationNamesOne() {
    System.setProperty(SETTING, "postgres:15.10-alpine");

    DockerContainersManager.init(WithoutImage.class);
    assertPostgresRuns("postgres:15.10-alpine");
    RunningContainers.stopAll();

    DockerContainersManager.init(Newer.class);
    assertPostgresRuns("postgres:17.5-alpine");
    assertEquals(ContainerRegistry.getPostgres().getJdbcUrl(), System.getProperty("spring.datasource.url"));
  }

  @AfterEach
  void stopContainers() {
    System.clearProperty(ARTEMIS_SETTING);
    System.clearProperty(SETTING);
    RunningContainers.stopAll();
  }

  @EnableKafkaContainer(image = "apache/kafka:4.3.2")
  @EnableRedis(image = "redis:7.4.1")
  @EnableS3
  @EnableSqs(image = "floci/floci:2.4.0")
  @EnableWireMock(image = "wiremock/wiremock:3.13.2")
  static class ManyImages {
  }

  @EnableKms(image = "floci/floci:2.7.0")
  static class NewerEmulator {
  }

  @EnableMariaDb(image = "mariadb:11.8.10")
  static class OlderMariaDb {
  }

  @EnableMySql(image = "mysql:8.4.13")
  static class OlderMySql {
  }

  @EnablePostgres(image = "postgres:15.10-alpine")
  static class Older {
  }

  @EnablePostgres(image = "postgres:17.5-alpine")
  static class Newer {
  }

  @EnablePostgres
  static class WithoutImage {
  }
}
