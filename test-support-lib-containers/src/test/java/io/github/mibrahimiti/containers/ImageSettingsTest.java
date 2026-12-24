package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.internal.common.ContainerImage;
import io.github.mibrahimiti.containers.internal.model.ImageName;
import io.github.mibrahimiti.containers.internal.services.ImageSettings;

class ImageSettingsTest {
  private static final String POSTGRES = "test-support-lib.images.postgres";
  private static final String UNKNOWN = "test-support-lib.images.postgresql";

  @AfterEach
  void clearProperties() {
    System.clearProperty(POSTGRES);
    System.clearProperty(UNKNOWN);
  }

  @Test
  void shouldFindTheImageOfTheApplicationContext() {
    MockEnvironment environment = new MockEnvironment().withProperty(POSTGRES, "postgres:15.10-alpine");

    assertEquals("postgres:15.10-alpine", ImageSettings.imageOfApplication(ContainerImage.POSTGRES, environment).orElseThrow().asCanonicalNameString());
    assertTrue(ImageSettings.imageOfApplication(ContainerImage.REDIS, environment).isEmpty());
  }

  @Test
  void shouldTakeTheImageOfTheAnnotation() {
    DockerImageName chosenImage = ImageSettings.imageOfAnnotation(ContainerImage.POSTGRES, new ImageName("registry.example.com/postgres:17.5"));

    assertEquals("registry.example.com/postgres:17.5", chosenImage.asCanonicalNameString());
    assertTrue(chosenImage.isCompatibleWith(DockerImageName.parse("postgres")), chosenImage + " is not accepted as PostgreSQL");
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "postgres:15.10-alpine",
      " postgres:15.10-alpine ",
      "registry.example.com/team/postgres:15",
      "localhost:5000/postgres:latest",
      "postgres@sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"})
  void shouldTakeTheImageOfTheProject(String image) {
    System.setProperty(POSTGRES, image);

    DockerImageName chosenImage = ImageSettings.imageOf(ContainerImage.POSTGRES, List.of());

    assertDoesNotThrow(() -> ImageSettings.requireReadable(List.of()));
    assertEquals(image.trim(), chosenImage.asCanonicalNameString());
    assertTrue(chosenImage.isCompatibleWith(DockerImageName.parse("postgres")), chosenImage + " is not accepted as PostgreSQL");
  }

  @ParameterizedTest
  @EnumSource(ContainerImage.class)
  void shouldTakeTheImageOfTheLibraryWhenTheProjectHasNone(ContainerImage image) {
    assertEquals(image.getRepository() + ":" + image.getTag(), ImageSettings.imageOf(image, List.of()).asCanonicalNameString());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "15.10", "postgres", "postgres:", "localhost:5000/postgres", "postgres:15 alpine"})
  void shouldRejectAnImageWithoutAVersion(String image) {
    System.setProperty(POSTGRES, image);

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> ImageSettings.requireReadable(List.of()));

    assertTrue(failure.getMessage().startsWith(POSTGRES), failure.getMessage());
  }

  @Test
  void shouldRejectANameItDoesNotKnow() {
    System.setProperty(UNKNOWN, "postgres:15.10-alpine");

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> ImageSettings.requireReadable(List.of()));

    assertTrue(failure.getMessage().startsWith(UNKNOWN), failure.getMessage());
    assertTrue(failure.getMessage().contains("test-support-lib.images.aws-emulator"), failure.getMessage());
  }
}
