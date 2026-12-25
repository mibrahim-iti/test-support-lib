package io.github.mibrahimiti.containers.annotations.aws;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts the AWS emulator for AWS Step Functions, the same as {@code @EnableTestContainers(ContainerType.STEP_FUNCTIONS)}.
 * Next to other enabling annotations it adds its container to theirs.
 *
 * @see EnableTestContainers
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@EnableTestContainers({ContainerType.STEP_FUNCTIONS})
public @interface EnableStepFunctions {
  /**
   * The image of the emulator with its version, such as {@code floci/floci:2.4.0}. It wins over the setting {@code test-support-lib.images.aws-emulator}, which
   * counts for the whole project. One emulator serves every AWS service of a test, so naming the image once is enough, and two different ones are refused.
   */
  String image() default "";
}
