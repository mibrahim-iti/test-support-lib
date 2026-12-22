package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestContext;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.enums.ContainerType;
import com.testing.containers.listeners.SelectiveContainersListener;
import com.testing.containers.registry.ContainerRegistry;

/**
 * Containers declared on a test method live from just before that method until just after it.
 */
class SelectiveContainersListenerIntegrationTest {
  @Test
  void shouldStartAndStopMethodLevelContainersAroundTheTestMethod() throws NoSuchMethodException {
    TestContext testContext = mock(TestContext.class);
    doReturn(MethodLevel.class.getDeclaredMethod("methodWithContainers")).when(testContext).getTestMethod();
    SelectiveContainersListener listener = new SelectiveContainersListener();

    listener.beforeTestMethod(testContext);
    assertTrue(ContainerRegistry.get(ContainerType.WIREMOCK).isRunning());

    listener.afterTestMethod(testContext);
    assertFalse(ContainerRegistry.isEnabled(ContainerType.WIREMOCK));
  }

  @AfterEach
  void stopContainers() {
    ContainerRegistry.cleanup();
  }

  static class MethodLevel {
    @EnableTestContainers({ContainerType.WIREMOCK})
    void methodWithContainers() {
    }
  }
}
