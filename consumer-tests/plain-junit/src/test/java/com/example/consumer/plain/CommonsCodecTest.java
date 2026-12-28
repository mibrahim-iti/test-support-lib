package com.example.consumer.plain;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.module.ModuleDescriptor.Version;

import org.junit.jupiter.api.Test;

/**
 * Testcontainers asks for a Commons Codec with a known vulnerability, CVE-2026-119078. The library brings a newer one, and a project has to get that.
 */
class CommonsCodecTest {
  @Test
  void shouldBeTheVersionOfTheLibrary() throws ClassNotFoundException {
    String version = Class.forName("org.apache.commons.codec.digest.DigestUtils").getPackage().getImplementationVersion();

    assertTrue(Version.parse(version).compareTo(Version.parse("1.23.0")) >= 0, "Commons Codec is %s".formatted(version));
  }
}
