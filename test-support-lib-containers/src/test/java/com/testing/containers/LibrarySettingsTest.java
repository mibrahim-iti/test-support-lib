package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import com.testing.containers.services.LibrarySettings;

/**
 * The file {@code test-support-lib.yml} of these tests says that containers are not kept. The application context of a Spring test class wins over the
 * file, and a system property wins over both.
 */
class LibrarySettingsTest {
  @AfterEach
  void clearProperty() {
    System.clearProperty(LibrarySettings.KEEP_CONTAINERS);
  }

  @Test
  void shouldFollowTheFileWhenNothingElseHasTheSetting() {
    assertEquals(Optional.of(false), LibrarySettings.keepContainers());
    assertEquals(Optional.of(false), LibrarySettings.keepContainers(new MockEnvironment()));
  }

  @Test
  void shouldLetTheApplicationContextWinOverTheFile() {
    MockEnvironment environment = new MockEnvironment().withProperty(LibrarySettings.KEEP_CONTAINERS, "true");

    assertEquals(Optional.of(true), LibrarySettings.keepContainers(environment));
  }

  @Test
  void shouldLetTheSystemPropertyWinOverTheApplicationContext() {
    MockEnvironment environment = new MockEnvironment().withProperty(LibrarySettings.KEEP_CONTAINERS, "true");
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "false");

    assertEquals(Optional.of(false), LibrarySettings.keepContainers(environment));
  }

  @Test
  void shouldLetTheSystemPropertyWinOverTheFile() {
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "true");

    assertEquals(Optional.of(true), LibrarySettings.keepContainers());
  }
}
