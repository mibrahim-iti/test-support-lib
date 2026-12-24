package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * The first test of the examples page: it needs nothing but the library, so it shows whether the project and Docker are ready.
 */
@EnablePostgres
class FirstContainerTest {
  @Test
  void shouldStartAContainer() {
    assertTrue(ContainerRegistry.getPostgres().isRunning());
  }
}
