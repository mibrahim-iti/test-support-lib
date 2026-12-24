package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.ContainerImage;

class ContainerImageTest {
  @ParameterizedTest
  @EnumSource(ContainerType.class)
  void shouldHaveAnImageForEveryContainerType(ContainerType containerType) {
    assertEquals(containerType.isAwsService(), ContainerImage.of(containerType) == ContainerImage.AWS_EMULATOR);
  }

  @ParameterizedTest
  @EnumSource(ContainerImage.class)
  void shouldPinEveryImageToFixedVersion(ContainerImage image) {
    assertFalse(image.getRepository().isBlank());
    assertTrue(image.getTag().matches("\\d+(\\.\\d+){1,2}(-alpine)?"), image + " is not pinned to a fixed version: " + image.getTag());
  }
}
