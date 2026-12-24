package com.example.consumer.gradle;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.cache.EnableValkey;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

@EnableValkey
class SecondValkeyTest {
  @Test
  void shouldStartAContainer() {
    SeenContainers.check(ContainerRegistry.getValkey());
  }
}
