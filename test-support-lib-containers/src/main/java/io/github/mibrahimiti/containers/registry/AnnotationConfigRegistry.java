package io.github.mibrahimiti.containers.registry;

import com.github.tomakehurst.wiremock.client.WireMock;

import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.internal.registry.WireMockConfigRegistry;

/**
 * Checks the paths that a test has declared with {@link WireMockConfig}.
 */
public final class AnnotationConfigRegistry {
  private AnnotationConfigRegistry() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Fails when one of the declared paths was not requested.
   */
  public static void verifyRequests() {
    for (WireMockConfig wireMockConfig : WireMockConfigRegistry.getWireMockConfigs()) {
      WireMock.verify(WireMock.getRequestedFor(WireMock.urlEqualTo(wireMockConfig.path())));
    }
  }
}
