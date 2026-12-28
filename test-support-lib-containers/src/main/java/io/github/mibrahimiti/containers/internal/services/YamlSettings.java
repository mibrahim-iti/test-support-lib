package io.github.mibrahimiti.containers.internal.services;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Collection;
import java.util.Map;
import java.util.Properties;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Reads a YAML file as properties, the way Spring Boot reads {@code application.yml}: nested names are joined with a dot, and a later document of the file
 * wins over an earlier one. It does so without Spring, because a project without Spring can have such a file as well. A list of plain values, such as profiles,
 * becomes one value with commas. Other lists are left out: no setting of the library is one.
 */
public final class YamlSettings {
  private YamlSettings() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * @throws IllegalStateException when the file is not valid YAML
   */
  public static Properties read(URL location) {
    Assert.notNull(location, "location must not be null");

    return read(location, document -> true);
  }

  /**
   * The same, with only the documents of the file that are wanted.
   *
   * @throws IllegalStateException when the file is not valid YAML
   */
  static Properties read(URL location, Predicate<Properties> isWanted) {
    Assert.notNull(location, "location must not be null");
    Assert.notNull(isWanted, "isWanted must not be null");

    LoaderOptions options = new LoaderOptions();
    options.setAllowDuplicateKeys(false);

    Properties properties = new Properties();
    try (InputStream content = location.openStream()) {
      for (Object document : new Yaml(new SafeConstructor(options)).loadAll(content)) {
        Properties ofDocument = new Properties();
        // A document without content is null
        if (document != null) {
          add(document, "", ofDocument);
        }
        if (isWanted.test(ofDocument)) {
          properties.putAll(ofDocument);
        }
      }
    } catch (YAMLException e) {
      throw new IllegalStateException("Cannot read %s".formatted(location), e);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read %s".formatted(location), e);
    }
    return properties;
  }

  private static void add(Object value, String name, Properties properties) {
    if (value instanceof Map<?, ?> children) {
      String prefix = name.isEmpty() ? "" : "%s.".formatted(name);
      children.forEach((child, childValue) -> add(childValue == null ? "" : childValue, prefix + child, properties));
    } else if (value instanceof Collection<?> items) {
      if (items.stream().noneMatch(item -> item instanceof Map<?, ?> || item instanceof Collection<?>)) {
        properties.setProperty(name, items.stream().map(String::valueOf).collect(Collectors.joining(",")));
      }
    } else if (!name.isEmpty()) {
      properties.setProperty(name, String.valueOf(value));
    }
  }
}
