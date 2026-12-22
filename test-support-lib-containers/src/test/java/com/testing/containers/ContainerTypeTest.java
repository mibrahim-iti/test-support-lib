package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import com.testing.containers.enums.ContainerType;

class ContainerTypeTest {
  @Test
  void shouldReturnEmptySetForNoTypes() {
    assertTrue(ContainerType.setOf().isEmpty());
  }

  @Test
  void shouldCollectTypesWithoutDuplicates() {
    assertEquals(EnumSet.of(ContainerType.POSTGRES, ContainerType.SQS),
        ContainerType.setOf(ContainerType.SQS, ContainerType.POSTGRES, ContainerType.SQS));
  }
}
