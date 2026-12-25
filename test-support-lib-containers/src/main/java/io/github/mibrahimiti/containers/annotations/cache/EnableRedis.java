package io.github.mibrahimiti.containers.annotations.cache;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts a Redis container, the same as {@code @EnableTestContainers(ContainerType.REDIS)}. Next to other enabling annotations it adds its container to theirs.
 *
 * @see EnableTestContainers
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@EnableTestContainers({ContainerType.REDIS})
public @interface EnableRedis {
  /**
   * The image with its version, such as {@code redis:7.4.1}. It wins over the setting {@code test-support-lib.images.redis}, which counts for the
   * whole project. Without either, the version of the library runs.
   */
  String image() default "";
}
