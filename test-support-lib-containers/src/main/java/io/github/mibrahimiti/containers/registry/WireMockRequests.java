package io.github.mibrahimiti.containers.registry;

import com.github.tomakehurst.wiremock.client.WireMock;

import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.internal.registry.WireMockStubRegistry;

/**
 * Checks the paths that a test has declared with {@link WireMockStub}.
 */
public final class WireMockRequests {
  private WireMockRequests() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Fails when one of the declared paths was not requested.
   */
  public static void verify() {
    for (WireMockStub wireMockStub : WireMockStubRegistry.getWireMockStubs()) {
      WireMock.verify(WireMock.getRequestedFor(WireMock.urlEqualTo(wireMockStub.path())));
    }
  }
}
