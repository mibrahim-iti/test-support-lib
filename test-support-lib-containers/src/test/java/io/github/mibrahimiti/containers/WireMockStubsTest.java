package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.internal.registry.WireMockConfigRegistry;
import io.github.mibrahimiti.containers.internal.services.WireMockStubs;

class WireMockStubsTest {
  @Test
  void shouldDoNothingWithoutWireMockAndWithoutConfigs() {
    assertDoesNotThrow(() -> WireMockStubs.apply(NoConfigs.class));

    assertTrue(WireMockConfigRegistry.getWireMockConfigs().isEmpty());
  }

  @Test
  void shouldRejectConfigsOnClassWhenWireMockIsNotEnabled() {
    assertThrowsExactly(IllegalStateException.class, () -> WireMockStubs.apply(ConfigsWithoutWireMock.class));
  }

  @Test
  void shouldRejectConfigsOnMethodWhenWireMockIsNotEnabled() throws NoSuchMethodException {
    Method methodWithConfig = ConfigsWithoutWireMock.class.getDeclaredMethod("methodWithConfig");

    assertThrowsExactly(IllegalStateException.class, () -> WireMockStubs.apply(methodWithConfig));
  }

  @Test
  void shouldRejectStubsOfAMethodWhenWireMockIsNotEnabled() throws NoSuchMethodException {
    Method methodWithConfig = ConfigsWithoutWireMock.class.getDeclaredMethod("methodWithConfig");

    assertThrowsExactly(IllegalStateException.class, () -> WireMockStubs.applyMethodStubs(methodWithConfig));
    assertTrue(WireMockConfigRegistry.getWireMockConfigs().isEmpty());
  }

  static class NoConfigs {
  }

  @WireMockConfig(path = "/api/first")
  @WireMockConfig(path = "/api/second", status = 404)
  static class ConfigsWithoutWireMock {
    @WireMockConfig(path = "/api/method")
    void methodWithConfig() {
    }
  }
}
