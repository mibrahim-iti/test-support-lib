package io.github.mibrahimiti.containers.annotations.aws;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts the AWS emulator for the Parameter Store of AWS Systems Manager, the same as {@code @EnableTestContainers(ContainerType.PARAMETER_STORE)}.
 * Next to other enabling annotations it adds its container to theirs.
 *
 * @see EnableTestContainers
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@EnableTestContainers({ContainerType.PARAMETER_STORE})
public @interface EnableParameterStore {
}
