package io.github.mibrahimiti.containers.internal.annotations;

import java.util.List;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * What one enabling annotation says.
 *
 * @param containerTypes the types to start
 * @param image the image that a shortcut annotation such as {@code @EnableRedis(image = "redis:7.4.1")} names, as it is written there. Empty when it names
 *     none
 */
public record EnablingAnnotation(List<ContainerType> containerTypes, String image) {
  static final String IMAGE = "image";

  public EnablingAnnotation {
    Assert.notNull(containerTypes, "containerTypes must not be null");
    Assert.notNull(image, "image must not be null");
    containerTypes = List.copyOf(containerTypes);
  }

  /**
   * Whether the annotation is one of the library. Each of its shortcut annotations has an image. What an annotation of the project around
   * {@code @EnableTestContainers} calls image can be something else.
   */
  static boolean isShortcut(Class<?> annotationType) {
    Assert.notNull(annotationType, "annotationType must not be null");

    return annotationType.getPackageName().startsWith(EnableTestContainers.class.getPackageName());
  }
}
