package com.testing.containers.internal.services;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.env.Environment;
import org.springframework.core.io.UrlResource;

/**
 * The settings a service can give the library. They are looked up in this order, and the first place that has a value decides:
 * <ol>
 * <li>a system property, so a single run can differ from what the files say;</li>
 * <li>for a Spring test class, the {@link Environment} of its application context: {@code application.yml}, the active profiles and everything else Spring
 * reads;</li>
 * <li>a file {@code test-support-lib.properties}, {@code test-support-lib.yml} or {@code test-support-lib.yaml} at the root of the test classpath.</li>
 * </ol>
 */
public final class LibrarySettings {
  // When more than one file exists, a later one wins for a setting that both have
  private static final String[] FILES = {"/test-support-lib.yaml", "/test-support-lib.yml", "/test-support-lib.properties"};
  /**
   * {@code true} keeps the containers when a test class ends, so the next test class that asks for the same container type gets the one that runs already.
   * They stop when the JVM exits. Without the setting, containers stop when the test class or test method that started them ends.
   */
  public static final String KEEP_CONTAINERS = "test-support-lib.keep-containers";
  // Read when a setting is first asked for and not when the class is loaded, so a file that cannot be read fails the test that asks, with its reason
  private static @Nullable Properties fromFiles;

  private LibrarySettings() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The setting for a test class without Spring. Empty when neither a system property nor a file has it.
   *
   * @throws IllegalStateException when the value is neither {@code true} nor {@code false}, or when a file of the library cannot be read
   */
  public static Optional<Boolean> keepContainers() {
    return firstSet(System.getProperty(KEEP_CONTAINERS), fromFiles().getProperty(KEEP_CONTAINERS));
  }

  /**
   * The setting for a Spring test class. Empty when no system property, no property of the application context and no file has it.
   *
   * @throws IllegalStateException when the value is neither {@code true} nor {@code false}, or when a file of the library cannot be read
   */
  public static Optional<Boolean> keepContainers(Environment environment) {
    return firstSet(System.getProperty(KEEP_CONTAINERS), environment.getProperty(KEEP_CONTAINERS), fromFiles().getProperty(KEEP_CONTAINERS));
  }

  /**
   * Fails when the setting cannot be read without an application context: a value that is neither true nor false, or a file that cannot be parsed.
   *
   * @throws IllegalStateException with the reason
   */
  public static void requireReadable() {
    for (String value : new String[] {System.getProperty(KEEP_CONTAINERS), fromFiles().getProperty(KEEP_CONTAINERS)}) {
      if (value != null) {
        requireTrueOrFalse(value);
      }
    }
  }

  private static Optional<Boolean> firstSet(@Nullable String... values) {
    for (String value : values) {
      if (value != null) {
        return Optional.of(trueOrFalse(value));
      }
    }
    return Optional.empty();
  }

  private static synchronized Properties fromFiles() {
    if (fromFiles == null) {
      fromFiles = load();
    }
    return fromFiles;
  }

  private static Properties load() {
    Properties settings = new Properties();
    for (String file : FILES) {
      URL location = LibrarySettings.class.getResource(file);
      if (location != null) {
        Properties ofFile = file.endsWith(".properties") ? readProperties(location) : readYaml(location);
        // YAML gives values such as true as a Boolean, and Properties.getProperty only answers with strings
        ofFile.forEach((name, value) -> settings.setProperty(String.valueOf(name), String.valueOf(value)));
      }
    }
    return settings;
  }

  private static Properties readProperties(URL location) {
    Properties properties = new Properties();
    try (InputStream content = location.openStream()) {
      properties.load(content);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + location, e);
    }
    return properties;
  }

  private static Properties readYaml(URL location) {
    YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
    yaml.setResources(new UrlResource(location));
    try {
      return Objects.requireNonNullElseGet(yaml.getObject(), Properties::new);
    } catch (RuntimeException e) {
      throw new IllegalStateException("Cannot read %s".formatted(location), e);
    }
  }

  /**
   * A value such as "yes" or "1" is a mistake to report: read as false, it would stop containers that the author meant to keep.
   */
  private static void requireTrueOrFalse(String value) {
    String trimmed = value.trim();
    if (!trimmed.equalsIgnoreCase("true") && !trimmed.equalsIgnoreCase("false")) {
      throw new IllegalStateException("%s must be true or false, and it is \"%s\"".formatted(KEEP_CONTAINERS, value));
    }
  }

  private static boolean trueOrFalse(String value) {
    requireTrueOrFalse(value);
    return Boolean.parseBoolean(value.trim());
  }
}
