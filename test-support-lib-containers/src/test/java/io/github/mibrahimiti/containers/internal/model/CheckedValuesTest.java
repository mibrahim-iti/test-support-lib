package io.github.mibrahimiti.containers.internal.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A value that exists is valid. {@code null} is covered by {@code CodeRulesTest}.
 */
class CheckedValuesTest {
  @Test
  void shouldPrintTheValueItself() {
    assertEquals("postgres:15", new ImageName("postgres:15").toString());
    assertEquals("test", new ProfileName("test").toString());
    assertEquals("test-support-lib.keep-containers", new SettingName("test-support-lib.keep-containers").toString());
    assertEquals("/api?name=Anna", new UrlPath("/api?name=Anna").toString());
    assertEquals("204", new HttpStatus(204).toString());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "postgres", "postgres:", "localhost:5000/postgres", "postgres:15 alpine", " postgres:15"})
  void shouldRefuseAnImageWithoutAVersion(String value) {
    assertThrowsExactly(IllegalArgumentException.class, () -> new ImageName(value));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "api", "http://localhost/api"})
  void shouldRefuseAPathWithoutASlash(String value) {
    assertThrowsExactly(IllegalArgumentException.class, () -> new UrlPath(value));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " "})
  void shouldRefuseAProfileWithoutAName(String value) {
    assertThrowsExactly(IllegalArgumentException.class, () -> new ProfileName(value));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "keep-containers", "test-support-lib."})
  void shouldRefuseASettingOfSomethingElse(String value) {
    assertThrowsExactly(IllegalArgumentException.class, () -> new SettingName(value));
  }

  @ParameterizedTest
  @ValueSource(ints = {-1, 0, 99, 600})
  void shouldRefuseAStatusThatDoesNotExist(int value) {
    assertThrowsExactly(IllegalArgumentException.class, () -> new HttpStatus(value));
  }
}
