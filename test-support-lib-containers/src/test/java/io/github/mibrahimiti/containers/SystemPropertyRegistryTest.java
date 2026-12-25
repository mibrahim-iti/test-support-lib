package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.internal.registry.SystemPropertyRegistry;

class SystemPropertyRegistryTest {
  private static final String EXISTING = "test-support-lib.existing";
  private static final String NEW = "test-support-lib.new";

  @AfterEach
  void removeProperties() {
    SystemPropertyRegistry.restore();
    System.clearProperty(EXISTING);
    System.clearProperty(NEW);
  }

  @Test
  void shouldGoBackToTheValueFromBeforeTheFirstChange() {
    System.setProperty(EXISTING, "original");

    SystemPropertyRegistry.set(Map.of(EXISTING, "first"));
    SystemPropertyRegistry.set(Map.of(EXISTING, "second"));
    assertEquals("second", System.getProperty(EXISTING));

    SystemPropertyRegistry.restore();
    assertEquals("original", System.getProperty(EXISTING));
  }

  @Test
  void shouldKeepAPropertyUntilEverythingIsRestored() {
    System.setProperty(EXISTING, "original");
    SystemPropertyRegistry.set(Map.of(EXISTING, "kept", NEW, "value"));

    SystemPropertyRegistry.restoreExcept(Set.of(EXISTING));
    assertEquals("kept", System.getProperty(EXISTING));
    assertNull(System.getProperty(NEW));

    SystemPropertyRegistry.restore();
    assertEquals("original", System.getProperty(EXISTING));
  }

  @Test
  void shouldLeaveAPropertyAloneAfterItWasRestored() {
    SystemPropertyRegistry.set(Map.of(NEW, "value"));
    SystemPropertyRegistry.restore();
    System.setProperty(NEW, "set by someone else");

    SystemPropertyRegistry.restore();

    assertEquals("set by someone else", System.getProperty(NEW));
  }

  @Test
  void shouldRemoveAPropertyThatDidNotExistBefore() {
    SystemPropertyRegistry.set(Map.of(NEW, "value"));
    assertEquals("value", System.getProperty(NEW));

    SystemPropertyRegistry.restore();

    assertNull(System.getProperty(NEW));
  }
}
