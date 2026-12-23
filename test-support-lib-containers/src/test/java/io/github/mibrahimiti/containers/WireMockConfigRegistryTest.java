package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.internal.registry.WireMockConfigRegistry;

class WireMockConfigRegistryTest {
  @Test
  void shouldExposeWireMockConfigsAsReadOnlyList() {
    List<WireMockConfig> wireMockConfigs = WireMockConfigRegistry.getWireMockConfigs();

    assertThrowsExactly(UnsupportedOperationException.class, wireMockConfigs::clear);
  }
}
