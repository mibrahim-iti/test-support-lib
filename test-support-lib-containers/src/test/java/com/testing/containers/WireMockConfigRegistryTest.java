package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.internal.registry.WireMockConfigRegistry;

class WireMockConfigRegistryTest {
  @Test
  void shouldExposeWireMockConfigsAsReadOnlyList() {
    List<WireMockConfig> wireMockConfigs = WireMockConfigRegistry.getWireMockConfigs();

    assertThrowsExactly(UnsupportedOperationException.class, wireMockConfigs::clear);
  }
}
