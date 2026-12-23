package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableS3OnlyTest;
import io.github.mibrahimiti.containers.common.AwsEmulatorContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * A shortcut annotation starts one container type. Its system properties exist while the class runs.
 */
@EnableS3OnlyTest
class ShortcutAnnotationTest {
  @Test
  void shouldAnnounceTheServiceThroughSystemProperties() {
    AwsEmulatorContainer emulator = ContainerRegistry.getS3();

    assertEquals(emulator.getEndpoint().toString(), System.getProperty("spring.cloud.aws.s3.endpoint"));
    assertEquals("test", System.getProperty("aws.accessKeyId"));
    assertEquals("test", System.getProperty("aws.secretAccessKey"));
    assertEquals("us-east-1", System.getProperty("aws.region"));
    assertNull(System.getProperty("spring.cloud.aws.sqs.endpoint"));
  }

  @Test
  void shouldStartOnlyItsOwnContainerType() {
    assertTrue(ContainerRegistry.getS3().isRunning());
    assertFalse(ContainerRegistry.isEnabled(ContainerType.SQS));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.POSTGRES));
  }
}
