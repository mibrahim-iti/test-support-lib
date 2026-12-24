package io.github.mibrahimiti.containers.internal.services;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.internal.common.ContainerImage;

/**
 * The images a project chooses instead of those of the library, as in {@code test-support-lib.images.postgres=postgres:15.10-alpine}. An annotation can name
 * another one for its test.
 * <p>
 * The containers start before Spring builds the application context, because the context needs their addresses. So the library reads the setting itself. The
 * first place that has it decides: a system property, the files of the active profiles, {@code application.yaml}, a file of the library.
 */
public final class ImageSettings {
  // A tag or a digest at the end. The port of a registry, as in localhost:5000/postgres, is neither
  private static final Pattern IMAGE_WITH_VERSION = Pattern.compile("\\S+(:\\w[\\w.-]*|@sha256:[0-9a-f]{64})");
  public static final String PREFIX = "test-support-lib.images.";

  private ImageSettings() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The image a container is started with. The first of these that exists decides: the one the annotation of the test names, the one the project has set, the
   * one of the library.
   *
   * @param imageOfAnnotation {@code null} when the annotation names none
   * @param profilesOfTest    the profiles that the test names itself
   * @throws IllegalStateException when the chosen image has no version
   */
  public static DockerImageName imageOf(ContainerImage image, @Nullable String imageOfAnnotation, List<String> profilesOfTest) {
    if (imageOfAnnotation != null) {
      return parse(requireVersion("The image of the annotation", imageOfAnnotation, image), image);
    }
    String imageOfProject = imageOfProject(image, profilesOfTest);
    return parse(imageOfProject == null ? "%s:%s".formatted(image.getRepository(), image.getTag()) : imageOfProject, image);
  }

  /**
   * The image that the application context names for a container. Empty when it names none.
   *
   * @throws IllegalStateException when that image has no version
   */
  public static Optional<DockerImageName> imageOf(ContainerImage image, Environment environment) {
    String setting = nameOf(image);
    return Optional.ofNullable(environment.getProperty(setting)).map(value -> parse(requireVersion(setting, value, image), image));
  }

  /**
   * Fails when a setting names an image the library does not have, or has a value that is not an image with a version.
   *
   * @throws IllegalStateException with the reason
   */
  public static void requireReadable(List<String> profilesOfTest) {
    List<String> knownSettings = Arrays.stream(ContainerImage.values()).map(ImageSettings::nameOf).toList();
    Set<String> settings = new TreeSet<>(LibrarySettings.namesWithoutSpring());
    settings.addAll(ApplicationFiles.ofTheTestClasspath(profilesOfTest).stringPropertyNames());
    for (String setting : settings) {
      if (setting.startsWith(PREFIX) && !knownSettings.contains(setting)) {
        throw new IllegalStateException("%s is not known. The settings for images are %s".formatted(setting, String.join(", ", knownSettings)));
      }
    }
    for (ContainerImage image : ContainerImage.values()) {
      imageOfProject(image, profilesOfTest);
    }
  }

  static String nameOf(ContainerImage image) {
    return PREFIX + image.getSettingName();
  }

  private static @Nullable String imageOfProject(ContainerImage image, List<String> profilesOfTest) {
    String setting = nameOf(image);
    // A system property wins over every file, and Spring sees it the same way
    String value = System.getProperty(setting, ApplicationFiles.ofTheTestClasspath(profilesOfTest).getProperty(setting));
    if (value == null) {
      value = LibrarySettings.valueWithoutSpring(setting);
    }
    return value == null ? null : requireVersion(setting, value, image);
  }

  /**
   * Testcontainers accepts only the images it knows, and an image of a private registry or a variant such as redis-stack has another name.
   */
  private static DockerImageName parse(String chosenImage, ContainerImage image) {
    return DockerImageName.parse(chosenImage).asCompatibleSubstituteFor(image.getRepository());
  }

  /**
   * Without a version Docker takes the newest image, and the tests would change on a day nobody changed anything.
   */
  private static String requireVersion(String source, String value, ContainerImage image) {
    String chosenImage = value.trim();
    if (!IMAGE_WITH_VERSION.matcher(chosenImage).matches()) {
      throw new IllegalStateException("%s must be an image with a version, such as %s:%s, and it is \"%s\""
          .formatted(source, image.getRepository(), image.getTag(), value));
    }
    return chosenImage;
  }
}
