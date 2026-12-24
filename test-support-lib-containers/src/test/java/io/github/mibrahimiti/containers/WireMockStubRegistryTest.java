package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.internal.registry.WireMockStubRegistry;

class WireMockStubRegistryTest {
  @Test
  void shouldExposeWireMockStubsAsReadOnlyList() {
    List<WireMockStub> wireMockStubs = WireMockStubRegistry.getWireMockStubs();

    assertThrowsExactly(UnsupportedOperationException.class, wireMockStubs::clear);
  }
}
