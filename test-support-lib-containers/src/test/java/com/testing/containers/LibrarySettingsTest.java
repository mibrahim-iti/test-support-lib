package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.testing.containers.services.LibrarySettings;

/**
 * The file {@code test-support-lib.properties} of these tests says that containers are not kept; a system property wins over the file.
 */
class LibrarySettingsTest {
  @AfterEach
  void clearProperty() {
    System.clearProperty(LibrarySettings.KEEP_CONTAINERS);
  }

  @Test
  void shouldFollowTheFileWithoutASystemProperty() {
    assertFalse(LibrarySettings.keepContainers());
  }

  @Test
  void shouldLetTheSystemPropertyWinOverTheFile() {
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "true");

    assertTrue(LibrarySettings.keepContainers());
  }
}
