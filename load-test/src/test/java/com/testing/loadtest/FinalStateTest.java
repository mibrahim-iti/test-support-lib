package com.testing.loadtest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import com.testing.containers.enums.ContainerType;

/**
 * Runs after every scenario, see {@link SeededOrder}: nothing may be in use any more, no property may be left, and without kept containers nothing may run.
 */
class FinalStateTest {
  @Test
  void shouldLeaveNothingBehind() {
    Seen.writeSummary();

    Probe.verify(EnumSet.noneOf(ContainerType.class), EnumSet.noneOf(ContainerType.class));
    assertNull(System.getProperty("aws.accessKeyId"), "The AWS credentials are left over");
    assertNull(System.getProperty("spring.cloud.aws.region.static"), "The AWS region is left over");
    if (!Seen.keepsContainers()) {
      assertEquals(0, Seen.runningContainers(), "Containers still run although nothing keeps them");
    }
  }
}
