package com.testing.containers.services;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Properties;

/**
 * The settings a service can give the library: as a system property, or in a file {@code test-support-lib.properties} at the root of the test classpath. The
 * system property wins, so a single run can differ from what the file says.
 */
public final class LibrarySettings {
  private static final String FILE = "/test-support-lib.properties";
  /**
   * {@code true} keeps the containers when a test class ends, so the next test class that asks for the same container type gets the one that runs already.
   * They stop when the JVM exits. Without the setting, containers stop when the test class or test method that started them ends.
   */
  public static final String KEEP_CONTAINERS = "test-support-lib.keep-containers";
  private static final Properties fromFile = load();

  private LibrarySettings() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  public static boolean keepContainers() {
    return Boolean.parseBoolean(System.getProperty(KEEP_CONTAINERS, fromFile.getProperty(KEEP_CONTAINERS)));
  }

  private static Properties load() {
    Properties properties = new Properties();
    URL file = LibrarySettings.class.getResource(FILE);
    if (file == null) {
      return properties;
    }

    try (InputStream content = file.openStream()) {
      properties.load(content);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + FILE, e);
    }
    return properties;
  }
}
