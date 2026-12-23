package io.github.mibrahimiti.containers.internal.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.github.mibrahimiti.containers.annotations.WireMockConfig;

/**
 * The {@code @WireMockConfig} stubs that the current test class and test method have declared.
 */
public final class WireMockConfigRegistry {
  private static final List<WireMockConfig> wireMockConfigs = new ArrayList<>();

  private WireMockConfigRegistry() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  public static void clear() {
    wireMockConfigs.clear();
  }

  public static List<WireMockConfig> getWireMockConfigs() {
    return Collections.unmodifiableList(wireMockConfigs);
  }

  public static void registerWireMockConfig(WireMockConfig... configs) {
    if (configs.length > 0) {
      wireMockConfigs.addAll(List.of(configs));
    }
  }

  /**
   * Forgets the given configs again, for example the ones of a test method that has ended.
   */
  public static void unregisterWireMockConfig(List<WireMockConfig> configs) {
    for (WireMockConfig config : configs) {
      wireMockConfigs.remove(config);
    }
  }
}
