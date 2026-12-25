package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;

import com.jayway.jsonpath.JsonPath;

import io.github.mibrahimiti.containers.internal.common.ContainerImage;
import io.github.mibrahimiti.containers.internal.services.ImageSettings;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;

/**
 * An IDE completes the settings of the library in {@code application.yaml} from a file that nothing else reads, so only this test notices a missing one.
 */
class ConfigurationMetadataTest {
  @Test
  void shouldDescribeEverySetting() throws IOException {
    Set<String> settings = new TreeSet<>(Arrays.stream(ContainerImage.values()).map(image -> ImageSettings.PREFIX + image.getSettingName()).toList());
    settings.add(LibrarySettings.CHECK_ADDRESSES);
    settings.add(LibrarySettings.KEEP_CONTAINERS);

    // Other libraries on the classpath have a file of the same name
    try (InputStream metadata = new FileSystemResource("src/main/resources/META-INF/spring-configuration-metadata.json").getInputStream()) {
      List<String> described = JsonPath.read(metadata, "$.properties[*].name");

      assertEquals(settings, new TreeSet<>(described));
    }
  }
}
