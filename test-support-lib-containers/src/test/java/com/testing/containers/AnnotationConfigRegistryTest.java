package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.testing.containers.annotations.WireMockConfig;
import com.testing.containers.registry.AnnotationConfigRegistry;

class AnnotationConfigRegistryTest {
  @Test
  void shouldExposeWireMockConfigsAsReadOnlyList() {
    List<WireMockConfig> wireMockConfigs = AnnotationConfigRegistry.getWireMockConfigs();

    assertThrowsExactly(UnsupportedOperationException.class, wireMockConfigs::clear);
  }
}
