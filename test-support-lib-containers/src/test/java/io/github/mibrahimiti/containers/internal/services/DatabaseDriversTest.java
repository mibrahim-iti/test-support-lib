package io.github.mibrahimiti.containers.internal.services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.enums.ContainerType;

class DatabaseDriversTest {
  @Test
  void shouldNameTheDriverThatIsMissing() throws IOException {
    try (URLClassLoader withoutDriver = new URLClassLoader(new URL[0], null)) {
      IllegalStateException failure =
          assertThrowsExactly(IllegalStateException.class, () -> DatabaseDrivers.requirePresent(EnumSet.of(ContainerType.MYSQL), withoutDriver));

      assertTrue(failure.getMessage().contains("com.mysql:mysql-connector-j"), failure.getMessage());
      assertDoesNotThrow(() -> DatabaseDrivers.requirePresent(EnumSet.of(ContainerType.POSTGRES), withoutDriver));
    }
  }
}
