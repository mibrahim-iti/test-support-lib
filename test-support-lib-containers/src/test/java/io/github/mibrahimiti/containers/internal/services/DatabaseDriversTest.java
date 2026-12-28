package io.github.mibrahimiti.containers.internal.services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.EnumSet;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.mibrahimiti.containers.enums.ContainerType;

class DatabaseDriversTest {
  @ParameterizedTest
  @CsvSource({"MARIADB, org.mariadb.jdbc:mariadb-java-client", "MYSQL, com.mysql:mysql-connector-j"})
  void shouldNameTheDriverThatIsMissing(ContainerType containerType, String artifact) throws IOException {
    try (URLClassLoader withoutDriver = new URLClassLoader(new URL[0], null)) {
      IllegalStateException failure =
          assertThrowsExactly(IllegalStateException.class, () -> DatabaseDrivers.requirePresent(EnumSet.of(containerType), withoutDriver));

      assertTrue(failure.getMessage().startsWith("The %s container".formatted(containerType)), failure.getMessage());
      assertTrue(failure.getMessage().contains(artifact), failure.getMessage());
      assertDoesNotThrow(() -> DatabaseDrivers.requirePresent(EnumSet.of(ContainerType.POSTGRES), withoutDriver));
    }
  }
}
