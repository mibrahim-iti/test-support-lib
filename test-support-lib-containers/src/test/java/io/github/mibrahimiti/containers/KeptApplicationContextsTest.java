package io.github.mibrahimiti.containers;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.EnumSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.KeptApplicationContexts;

/**
 * When a kept container is replaced, only the application contexts that were built with it are discarded. Discarding more would pass every other test and
 * only cost time, so it is checked here.
 */
class KeptApplicationContextsTest {
  private final TestContext builtWithPostgres = mock(TestContext.class);
  private final TestContext builtWithPostgresAndSqs = mock(TestContext.class);
  private final TestContext builtWithRedis = mock(TestContext.class);

  @AfterEach
  void forgetTheTestClasses() {
    KeptApplicationContexts.discard(EnumSet.allOf(ContainerType.class));
  }

  @Test
  void shouldDiscardAContextOnlyOnce() {
    KeptApplicationContexts.remember(builtWithPostgres, EnumSet.of(ContainerType.POSTGRES));

    KeptApplicationContexts.discard(EnumSet.of(ContainerType.POSTGRES));
    KeptApplicationContexts.discard(EnumSet.of(ContainerType.POSTGRES));

    verify(builtWithPostgres, times(1)).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
  }

  @Test
  void shouldDiscardEveryContextThatWasBuiltWithAReplacedContainer() {
    KeptApplicationContexts.remember(builtWithPostgres, EnumSet.of(ContainerType.POSTGRES));
    KeptApplicationContexts.remember(builtWithPostgresAndSqs, EnumSet.of(ContainerType.POSTGRES, ContainerType.SQS));

    KeptApplicationContexts.discard(EnumSet.of(ContainerType.POSTGRES, ContainerType.WIREMOCK));

    verify(builtWithPostgres).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
    verify(builtWithPostgresAndSqs).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
  }

  @Test
  void shouldLeaveAContextThatWasBuiltWithOtherContainers() {
    KeptApplicationContexts.remember(builtWithPostgres, EnumSet.of(ContainerType.POSTGRES));
    KeptApplicationContexts.remember(builtWithRedis, EnumSet.of(ContainerType.REDIS));

    KeptApplicationContexts.discard(EnumSet.of(ContainerType.POSTGRES));

    verify(builtWithPostgres).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
    verify(builtWithRedis, never()).markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
  }
}
