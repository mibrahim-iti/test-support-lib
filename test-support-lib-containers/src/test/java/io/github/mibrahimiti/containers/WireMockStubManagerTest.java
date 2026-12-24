package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.internal.registry.WireMockStubRegistry;
import io.github.mibrahimiti.containers.internal.services.WireMockStubManager;

class WireMockStubManagerTest {
  @Test
  void shouldDoNothingWithoutWireMockAndWithoutStubs() {
    assertDoesNotThrow(() -> WireMockStubManager.apply(NoStubs.class));

    assertTrue(WireMockStubRegistry.getWireMockStubs().isEmpty());
  }

  @Test
  void shouldRejectStubsOnClassWhenWireMockIsNotEnabled() {
    assertThrowsExactly(IllegalStateException.class, () -> WireMockStubManager.apply(StubsWithoutWireMock.class));
  }

  @Test
  void shouldRejectStubsOnMethodWhenWireMockIsNotEnabled() throws NoSuchMethodException {
    Method methodWithStub = StubsWithoutWireMock.class.getDeclaredMethod("methodWithStub");

    assertThrowsExactly(IllegalStateException.class, () -> WireMockStubManager.apply(methodWithStub));
  }

  @Test
  void shouldRejectStubsOfAMethodWhenWireMockIsNotEnabled() throws NoSuchMethodException {
    Method methodWithStub = StubsWithoutWireMock.class.getDeclaredMethod("methodWithStub");

    assertThrowsExactly(IllegalStateException.class, () -> WireMockStubManager.applyMethodStubs(methodWithStub));
    assertTrue(WireMockStubRegistry.getWireMockStubs().isEmpty());
  }

  static class NoStubs {
  }

  @WireMockStub(path = "/api/first")
  @WireMockStub(path = "/api/second", status = 404)
  static class StubsWithoutWireMock {
    @WireMockStub(path = "/api/method")
    void methodWithStub() {
    }
  }
}
