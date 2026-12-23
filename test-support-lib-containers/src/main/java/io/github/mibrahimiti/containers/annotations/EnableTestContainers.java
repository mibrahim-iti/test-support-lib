package io.github.mibrahimiti.containers.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.extension.ExtendWith;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;

/**
 * Starts the given containers for a test class, or without Spring also for a single test method. On a Spring test class the
 * {@code ContainersTestExecutionListener} does the work, which Spring finds through {@code META-INF/spring.factories}. No annotation of the library may name a
 * class of Spring: a project without Spring would get compiler warnings for it.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@ExtendWith(JupiterContainersExtension.class)
public @interface EnableTestContainers {
  ContainerType[] value() default {};
}
