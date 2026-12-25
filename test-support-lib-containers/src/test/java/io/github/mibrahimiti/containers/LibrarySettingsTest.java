package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

import io.github.mibrahimiti.containers.internal.services.KeepContainers;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;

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
  void shouldAcceptTrueAndFalseInAnyCaseAndWithSpaces() {
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, " TRUE ");
    assertEquals(KeepContainers.YES, LibrarySettings.keepContainers());

    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "False");
    assertEquals(KeepContainers.NO, LibrarySettings.keepContainers());
  }

  @Test
  void shouldCheckAddressesUnlessTheSettingSaysOtherwise() {
    MockEnvironment environment = new MockEnvironment();
    assertTrue(LibrarySettings.checksAddresses(environment));

    environment.setProperty(LibrarySettings.CHECK_ADDRESSES, "false");
    assertFalse(LibrarySettings.checksAddresses(environment));

    environment.setProperty(LibrarySettings.CHECK_ADDRESSES, "no");
    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> LibrarySettings.checksAddresses(environment));
    assertTrue(failure.getMessage().contains(LibrarySettings.CHECK_ADDRESSES), failure.getMessage());
  }

  @Test
  void shouldFollowTheFileWhenNothingElseHasTheSetting() {
    assertEquals(KeepContainers.NO, LibrarySettings.keepContainers());
    assertEquals(KeepContainers.NO, LibrarySettings.keepContainers(new MockEnvironment()));
  }

  @Test
  void shouldLetTheApplicationContextWinOverTheFile() {
    MockEnvironment environment = new MockEnvironment().withProperty(LibrarySettings.KEEP_CONTAINERS, "true");

    assertEquals(KeepContainers.YES, LibrarySettings.keepContainers(environment));
  }

  @ParameterizedTest
  @ValueSource(strings = {"yes", "on", "1", ""})
  void shouldRejectAValueThatIsNeitherTrueNorFalse(String value) {
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, value);

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, LibrarySettings::keepContainers);

    assertTrue(failure.getMessage().contains(LibrarySettings.KEEP_CONTAINERS), failure.getMessage());
  }

  @Test
  void shouldRejectSuchAValueFromTheApplicationContextAsWell() {
    MockEnvironment environment = new MockEnvironment().withProperty(LibrarySettings.KEEP_CONTAINERS, "yes");

    assertThrowsExactly(IllegalStateException.class, () -> LibrarySettings.keepContainers(environment));
  }

  @Test
  void shouldLetTheSystemPropertyWinOverTheApplicationContext() {
    MockEnvironment environment = new MockEnvironment().withProperty(LibrarySettings.KEEP_CONTAINERS, "true");
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "false");

    assertEquals(KeepContainers.NO, LibrarySettings.keepContainers(environment));
  }

  @Test
  void shouldLetTheSystemPropertyWinOverTheFile() {
    System.setProperty(LibrarySettings.KEEP_CONTAINERS, "true");

    assertEquals(KeepContainers.YES, LibrarySettings.keepContainers());
  }
}
