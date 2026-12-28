package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.module.ModuleDescriptor.Version;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Testcontainers asks for older versions of these libraries, some with known vulnerabilities. The library brings newer ones, and a project has to get those.
 */
class CommonsVersionsTest {
  @ParameterizedTest
  @CsvSource({
      "org.apache.commons.codec.digest.DigestUtils, 1.23.0",
      "org.apache.commons.io.IOUtils, 2.22.0",
      "org.apache.commons.lang3.StringUtils, 3.22.0"
  })
  void shouldBeTheOnesOfTheLibrary(String className, String atLeast) throws ClassNotFoundException {
    String version = Class.forName(className).getPackage().getImplementationVersion();

    assertTrue(Version.parse(version).compareTo(Version.parse(atLeast)) >= 0, "%s has version %s".formatted(className, version));
  }
}
