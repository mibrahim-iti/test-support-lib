package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;
import org.springframework.test.context.TestExecutionListeners;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * A listener of the service next to the listener of the library, which is one of the defaults of Spring as long as the class merges with them.
 */
@SpringBootTest
@EnableWireMock
@TestExecutionListeners(listeners = OwnListenerIntegrationTest.ListenerOfTheService.class,
    mergeMode = TestExecutionListeners.MergeMode.MERGE_WITH_DEFAULTS)
class OwnListenerIntegrationTest {
  private static boolean listenerCalled;

  @Value("${wiremock.server.base-url}")
  private String baseUrl;

  @Test
  void shouldRunBothListeners() {
    assertTrue(listenerCalled);
    assertEquals(ContainerRegistry.getWireMock().getBaseUrl(), baseUrl);
  }

  static class ListenerOfTheService implements TestExecutionListener {
    @Override
    public void beforeTestMethod(TestContext testContext) {
      listenerCalled = true;
    }
  }
}
