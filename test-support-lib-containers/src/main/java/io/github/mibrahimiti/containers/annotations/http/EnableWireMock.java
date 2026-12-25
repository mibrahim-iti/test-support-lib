package io.github.mibrahimiti.containers.annotations.http;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts a WireMock container, the same as {@code @EnableTestContainers(ContainerType.WIREMOCK)}.
 * Next to other enabling annotations it adds its container to theirs. Its paths are declared with {@link WireMockStub}.
 *
 * @see EnableTestContainers
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@EnableTestContainers({ContainerType.WIREMOCK})
public @interface EnableWireMock {
  /**
   * The image with its version, such as {@code wiremock/wiremock:3.13.2}. It wins over the setting {@code test-support-lib.images.wiremock}, which
   * counts for the whole project. Without either, the version of the library runs.
   */
  String image() default "";
}
