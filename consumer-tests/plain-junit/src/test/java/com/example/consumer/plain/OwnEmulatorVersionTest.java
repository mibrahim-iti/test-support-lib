package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.aws.EnableS3;
import io.github.mibrahimiti.containers.annotations.aws.EnableSqs;
import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * One emulator serves every AWS service, so the image of one annotation counts for the other one as well.
 */
@EnableS3
@EnableSqs(image = "floci/floci:2.4.0")
class OwnEmulatorVersionTest {
  @Test
  void shouldRunTheVersionOfTheAnnotationForBothServices() {
    AwsEmulatorContainer emulator = ContainerRegistry.getSqs();

    assertTrue(emulator.getDockerImageName().endsWith("floci/floci:2.4.0"), emulator.getDockerImageName());
    assertSame(emulator, ContainerRegistry.getS3());
  }
}
