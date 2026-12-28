package io.github.mibrahimiti.containers.internal.services;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.core.env.Environment;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.internal.common.ContainerImage;
import io.github.mibrahimiti.containers.internal.model.ImageName;
import io.github.mibrahimiti.containers.internal.model.ProfileName;
import io.github.mibrahimiti.containers.internal.model.SettingName;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The images a project chooses instead of those of the library, as in {@code test-support-lib.images.postgres=postgres:15.10-alpine}. An annotation can name
 * another one for its test.
 * <p>
 * The containers start before Spring builds the application context, because the context needs their addresses. So the library reads the setting itself. The
 * first place that has it decides: a system property, the files of the active profiles, {@code application.yaml}, a file of the library.
 */
public final class ImageSettings {
  public static final String PREFIX = "test-support-lib.images.";
  private static final String IMAGE_REQUIRED = "image must not be null";

  private ImageSettings() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The image that the project has set, otherwise the one of the library.
   *
   * @param profilesOfTest the profiles that the test names itself
   * @throws IllegalStateException when the image of the project has no version
   */
  public static DockerImageName imageOf(ContainerImage image, List<ProfileName> profilesOfTest) {
    Assert.notNull(image, IMAGE_REQUIRED);
    Assert.notNull(profilesOfTest, "profilesOfTest must not be null");

    return asDockerImage(imageOfProject(image, profilesOfTest).orElseGet(image::getImageName), image);
  }

  /**
   * The image that the annotation of a test names. It wins over the one of the project.
   */
  public static DockerImageName imageOfAnnotation(ContainerImage image, ImageName imageOfAnnotation) {
    Assert.notNull(image, IMAGE_REQUIRED);
    Assert.notNull(imageOfAnnotation, "imageOfAnnotation must not be null");

    return asDockerImage(imageOfAnnotation, image);
  }

  /**
   * The image that the application context names for a container. Empty when it names none.
   *
   * @throws IllegalStateException when that image has no version
   */
  public static Optional<DockerImageName> imageOfApplication(ContainerImage image, Environment environment) {
    Assert.notNull(image, IMAGE_REQUIRED);
    Assert.notNull(environment, "environment must not be null");

    SettingName setting = nameOf(image);
    return Optional.ofNullable(environment.getProperty(setting.value())).map(value -> asDockerImage(imageName(setting, value), image));
  }

  /**
   * Fails when a setting names an image the library does not have, or has a value that is not an image with a version.
   *
   * @throws IllegalStateException with the reason
   */
  public static void requireReadable(List<ProfileName> profilesOfTest) {
    Assert.notNull(profilesOfTest, "profilesOfTest must not be null");

    List<String> knownSettings = Arrays.stream(ContainerImage.values()).map(image -> nameOf(image).value()).toList();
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

  static SettingName nameOf(ContainerImage image) {
    Assert.notNull(image, IMAGE_REQUIRED);

    return new SettingName(PREFIX + image.getSettingName());
  }

  /**
   * Testcontainers accepts only the images it knows, and an image of a private registry or a variant such as redis-stack has another name.
   */
  private static DockerImageName asDockerImage(ImageName imageName, ContainerImage image) {
    return DockerImageName.parse(imageName.value()).asCompatibleSubstituteFor(image.getRepository());
  }

  private static ImageName imageName(SettingName setting, String value) {
    try {
      return new ImageName(value.trim());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("%s cannot be used. %s".formatted(setting, e.getMessage()), e);
    }
  }

  private static Optional<ImageName> imageOfProject(ContainerImage image, List<ProfileName> profilesOfTest) {
    SettingName setting = nameOf(image);
    // A system property wins over every file, and Spring sees it the same way
    return Optional.ofNullable(System.getProperty(setting.value()))
        .or(() -> Optional.ofNullable(ApplicationFiles.ofTheTestClasspath(profilesOfTest).getProperty(setting.value())))
        .or(() -> LibrarySettings.valueWithoutSpring(setting))
        .map(value -> imageName(setting, value));
  }
}
