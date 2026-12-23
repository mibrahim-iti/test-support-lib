package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.EnableRedisOnlyTest;
import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Two test classes extend this one. Each gets a container of its own, whether containers are kept or not, because it asks for fresh containers.
 */
@EnableRedisOnlyTest
@FreshContainers
abstract class FreshContainerCheck {
  // The containers the classes that ran so far have seen. They run in one JVM, in an order that is not fixed.
  private static final List<String> containerIds = new ArrayList<>();

  @Test
  void shouldGetAContainerThatNoOtherClassHasUsed() {
    String containerId = ContainerRegistry.get(ContainerType.REDIS).getContainerId();

    assertFalse(containerIds.contains(containerId), "The container was used by an earlier class");
    containerIds.add(containerId);
  }
}
