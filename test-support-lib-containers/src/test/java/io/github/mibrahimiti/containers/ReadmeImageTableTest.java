package io.github.mibrahimiti.containers;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.ContainerImage;

/**
 * The README names the image of every container type. This test notices when the table and {@link ContainerImage} differ.
 */
class ReadmeImageTableTest {
  private static final Path README = Path.of("..", "README.md");
  // | `POSTGRES`        | `@EnablePostgres`       | `postgres:18.7-alpine`           |
  private static final Pattern ROW = Pattern.compile("\\| `(?<type>[A-Z0-9_]+)` +\\| `@\\w+` +\\| `(?<image>[^`]+)` +\\|");

  private static Map<String, String> imagesOfTheTable() throws IOException {
    try (Stream<String> lines = Files.lines(README)) {
      return lines.map(ROW::matcher).filter(Matcher::matches).collect(toMap(row -> row.group("type"), row -> row.group("image")));
    }
  }

  @ParameterizedTest
  @EnumSource(ContainerType.class)
  void shouldNameTheImageThatTheLibraryStarts(ContainerType containerType) throws IOException {
    String image = ContainerImage.of(containerType).getImageName().value();

    assertEquals(image, imagesOfTheTable().get(containerType.name()), "The image in the row %s of the README".formatted(containerType));
  }

  @Test
  void shouldNotNameAContainerTypeThatDoesNotExist() throws IOException {
    assertEquals(Arrays.stream(ContainerType.values()).map(ContainerType::name).collect(toSet()), imagesOfTheTable().keySet());
  }
}
