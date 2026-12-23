package io.github.mibrahimiti.containers.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.extension.ExtendWith;

import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;

/**
 * Holds several {@link WireMockConfig} annotations on one class or method. Java adds it when {@link WireMockConfig} is repeated.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@ExtendWith(JupiterContainersExtension.class)
public @interface WireMockConfigs {
  WireMockConfig[] value();
}
