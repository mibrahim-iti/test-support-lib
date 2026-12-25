package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.UrlResource;

import io.github.mibrahimiti.containers.internal.services.YamlSettings;

/**
 * The library reads its YAML file without Spring, and a project that knows {@code application.yml} expects the same result. So the test compares the two.
 */
class YamlSettingsTest {
  @TempDir
  private Path directory;

  private static Map<String, String> asStrings(Properties properties) {
    return properties.entrySet().stream()
        .collect(Collectors.toMap(entry -> String.valueOf(entry.getKey()), entry -> String.valueOf(entry.getValue())));
  }

  @Test
  void shouldFindNothingInAnEmptyFile() throws IOException {
    assertTrue(YamlSettings.read(file("# nothing but a comment")).isEmpty());
  }

  @Test
  void shouldJoinAListOfPlainValuesAndLeaveOutOtherLists() throws IOException {
    Properties settings = YamlSettings.read(file("profiles: [test, database]\nservers:\n  - name: one"));

    assertEquals(Map.of("profiles", "test,database"), asStrings(settings));
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "test-support-lib:\n  keep-containers: true",
      "test-support-lib.keep-containers: false",
      "test-support-lib:\n  keep-containers: \"yes\"\n  other: 5",
      "test-support-lib:\n  keep-containers:",
      "test-support-lib:\n  keep-containers: true\n---\ntest-support-lib:\n  keep-containers: false"
  })
  void shouldReadTheSameAsSpring(String content) throws IOException {
    URL location = file(content);
    YamlPropertiesFactoryBean spring = new YamlPropertiesFactoryBean();
    spring.setResources(new UrlResource(location));

    assertEquals(asStrings(Objects.requireNonNull(spring.getObject())), asStrings(YamlSettings.read(location)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"test-support-lib: [", "a: 1\na: 2"})
  void shouldReportAFileThatIsNotValid(String content) throws IOException {
    URL location = file(content);

    IllegalStateException failure = assertThrowsExactly(IllegalStateException.class, () -> YamlSettings.read(location));

    assertTrue(failure.getMessage().contains(location.toString()), failure.getMessage());
  }

  private URL file(String content) throws IOException {
    return Files.writeString(directory.resolve("settings.yml"), content).toUri().toURL();
  }
}
