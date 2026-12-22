package com.testing.containers.services;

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
  private static final Properties fromFiles = load();

  private LibrarySettings() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The setting for a test class without Spring. Empty when neither a system property nor a file has it.
   */
  public static Optional<Boolean> keepContainers() {
    return firstSet(System.getProperty(KEEP_CONTAINERS), fromFiles.getProperty(KEEP_CONTAINERS));
  }

  /**
   * The setting for a Spring test class. Empty when no system property, no property of the application context and no file has it.
   */
  public static Optional<Boolean> keepContainers(Environment environment) {
    return firstSet(System.getProperty(KEEP_CONTAINERS), environment.getProperty(KEEP_CONTAINERS), fromFiles.getProperty(KEEP_CONTAINERS));
  }

  private static Optional<Boolean> firstSet(@Nullable String... values) {
    for (String value : values) {
      if (value != null) {
        return Optional.of(Boolean.parseBoolean(value.trim()));
      }
    }
    return Optional.empty();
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
    return Objects.requireNonNullElseGet(yaml.getObject(), Properties::new);
  }
}
