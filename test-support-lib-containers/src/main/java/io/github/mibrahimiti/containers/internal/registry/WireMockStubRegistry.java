package io.github.mibrahimiti.containers.internal.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.github.mibrahimiti.containers.annotations.http.WireMockStub;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The {@code @WireMockStub} annotations that the current test class and test method have declared.
 */
public final class WireMockStubRegistry {
  private static final List<WireMockStub> wireMockStubs = new ArrayList<>();

  private WireMockStubRegistry() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  public static void clear() {
    wireMockStubs.clear();
  }

  public static List<WireMockStub> getWireMockStubs() {
    return Collections.unmodifiableList(wireMockStubs);
  }

  public static void registerWireMockStub(WireMockStub... stubs) {
    Assert.notNull(stubs, "stubs must not be null");

    if (stubs.length > 0) {
      wireMockStubs.addAll(List.of(stubs));
    }
  }

  /**
   * Forgets the given stubs again, for example the ones of a test method that has ended.
   */
  public static void unregisterWireMockStub(List<WireMockStub> stubs) {
    Assert.notNull(stubs, "stubs must not be null");

    for (WireMockStub stub : stubs) {
      wireMockStubs.remove(stub);
    }
  }
}
