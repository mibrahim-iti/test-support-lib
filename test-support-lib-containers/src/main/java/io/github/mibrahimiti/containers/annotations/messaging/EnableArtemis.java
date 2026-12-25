package io.github.mibrahimiti.containers.annotations.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts an Apache Artemis container, the same as {@code @EnableTestContainers(ContainerType.ARTEMIS)}.
 * Next to other enabling annotations it adds its container to theirs.
 *
 * @see EnableTestContainers
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@EnableTestContainers({ContainerType.ARTEMIS})
public @interface EnableArtemis {
  /**
   * The image with its version, such as {@code apache/artemis:2.57.0}. It wins over the setting {@code test-support-lib.images.artemis}, which counts for the
   * whole project. Without either, the version of the library runs.
   */
  String image() default "";
}
