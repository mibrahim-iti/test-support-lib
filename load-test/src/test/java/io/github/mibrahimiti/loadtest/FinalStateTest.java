package io.github.mibrahimiti.loadtest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.KeepContainers;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;

/**
 * Runs after every scenario, see {@link SeededOrder}: nothing may be in use any more, no address may be left, and without kept containers nothing may run.
 * With kept containers the opposite holds: they still run.
 */
class FinalStateTest {
  @Test
  void shouldLeaveNothingBehind() {
    Seen.writeSummary();

    Probe.verify(EnumSet.noneOf(ContainerType.class), EnumSet.noneOf(ContainerType.class));
    assertNull(System.getProperty("spring.cloud.aws.region.static"), "The AWS region is left over");
    assertEquals(Seen.keepsContainers(), LibrarySettings.keepContainers() == KeepContainers.YES,
        "The setting of the library differs from what the run expects");
    if (!Seen.keepsContainers()) {
      // With kept containers they stay, because the application of an earlier scenario can still use its AWS clients
      assertNull(System.getProperty("aws.accessKeyId"), "The AWS credentials are left over");
      assertEquals(0, Seen.runningContainers(), "Containers still run although nothing keeps them");
    } else if (Seen.sawContainers()) {
      assertTrue(Seen.runningContainers() > 0, "No container runs although the run keeps them");
    }
  }
}
