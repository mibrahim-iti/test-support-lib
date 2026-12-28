package io.github.mibrahimiti.containers.internal.services;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;

import io.github.mibrahimiti.containers.internal.model.SettingName;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The settings a service can give the library. They are looked up in this order, and the first place that has a value decides:
 * <ol>
 * <li>a system property, so a single run can differ from what the files say;</li>
 * <li>for a Spring test class, the {@link Environment} of its application context: {@code application.yml}, the active profiles and everything else Spring
 * reads;</li>
 * <li>a file {@code test-support-lib.properties}, {@code test-support-lib.yml} or {@code test-support-lib.yaml} at the root of the test classpath.</li>
 * </ol>
 * The images are needed before the application context exists, so they are looked up in another way, see {@link ImageSettings}.
 */
public final class LibrarySettings {
  // When more than one file exists, a later one wins for a setting that both have
  private static final String[] FILES = {"/test-support-lib.yaml", "/test-support-lib.yml", "/test-support-lib.properties"};
  /**
   * {@code false} allows the application of a test to connect to another server than the container, see {@link ApplicationAddresses}.
   */
  public static final String CHECK_ADDRESSES = "test-support-lib.check-addresses";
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
   * Whether the application may connect to nothing but the container. That is so unless a system property, the application context or a file says otherwise.
   *
   * @throws IllegalStateException when the value is neither {@code true} nor {@code false}, or when a file of the library cannot be read
   */
  public static boolean checksAddresses(Environment environment) {
    Assert.notNull(environment, "environment must not be null");

    return valueWithSpring(CHECK_ADDRESSES, environment).map(value -> isTrue(CHECK_ADDRESSES, value)).orElse(true);
  }

  /**
   * The setting for a test class without Spring. {@link KeepContainers#NOT_SET} when neither a system property nor a file has it.
   *
   * @throws IllegalStateException when the value is neither {@code true} nor {@code false}, or when a file of the library cannot be read
   */
  public static KeepContainers keepContainers() {
    return valueWithoutSpring(new SettingName(KEEP_CONTAINERS)).map(LibrarySettings::yesOrNo).orElse(KeepContainers.NOT_SET);
  }

  /**
   * The setting for a Spring test class. {@link KeepContainers#NOT_SET} when no system property, no property of the application context and no file has it.
   *
   * @throws IllegalStateException when the value is neither {@code true} nor {@code false}, or when a file of the library cannot be read
   */
  public static KeepContainers keepContainers(Environment environment) {
    Assert.notNull(environment, "environment must not be null");

    return valueWithSpring(KEEP_CONTAINERS, environment).map(LibrarySettings::yesOrNo).orElse(KeepContainers.NOT_SET);
  }

  /**
   * Fails when the setting cannot be read without an application context: a value that is neither true nor false, or a file that cannot be parsed.
   *
   * @throws IllegalStateException with the reason
   */
  public static void requireReadable() {
    Optional.ofNullable(System.getProperty(KEEP_CONTAINERS)).ifPresent(LibrarySettings::yesOrNo);
    Optional.ofNullable(fromFiles().getProperty(KEEP_CONTAINERS)).ifPresent(LibrarySettings::yesOrNo);
  }

  /**
   * The names of everything that is set as a system property or in a file of the library.
   */
  static Set<String> namesWithoutSpring() {
    Set<String> names = new TreeSet<>(fromFiles().stringPropertyNames());
    names.addAll(System.getProperties().stringPropertyNames());
    return names;
  }

  static Properties readProperties(URL location) {
    Assert.notNull(location, "location must not be null");

    Properties properties = new Properties();
    try (InputStream content = location.openStream()) {
      properties.load(content);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + location, e);
    }
    return properties;
  }

  /**
   * The value of a setting without an application context. Empty when neither a system property nor a file has it.
   */
  static Optional<String> valueWithoutSpring(SettingName name) {
    Assert.notNull(name, "name must not be null");

    return Optional.ofNullable(System.getProperty(name.value())).or(() -> Optional.ofNullable(fromFiles().getProperty(name.value())));
  }

  private static synchronized Properties fromFiles() {
    if (fromFiles == null) {
      fromFiles = load();
    }
    return fromFiles;
  }

  /**
   * A value such as "yes" or "1" is a mistake to report: read as false, it would stop containers that the author meant to keep.
   */
  private static boolean isTrue(String name, String value) {
    String trimmed = value.trim();
    if (!trimmed.equalsIgnoreCase("true") && !trimmed.equalsIgnoreCase("false")) {
      throw new IllegalStateException("%s must be true or false, and it is \"%s\"".formatted(name, value));
    }
    return Boolean.parseBoolean(trimmed);
  }

  private static Properties load() {
    Properties settings = new Properties();
    for (String file : FILES) {
      URL location = LibrarySettings.class.getResource(file);
      if (location != null) {
        Properties ofFile = file.endsWith(".properties") ? readProperties(location) : YamlSettings.read(location);
        settings.putAll(ofFile);
      }
    }
    return settings;
  }

  private static Optional<String> valueWithSpring(String name, Environment environment) {
    return Optional.ofNullable(System.getProperty(name))
        .or(() -> Optional.ofNullable(environment.getProperty(name)))
        .or(() -> Optional.ofNullable(fromFiles().getProperty(name)));
  }

  private static KeepContainers yesOrNo(String value) {
    return isTrue(KEEP_CONTAINERS, value) ? KeepContainers.YES : KeepContainers.NO;
  }
}
