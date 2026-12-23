package io.github.mibrahimiti.containers.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.extension.ExtendWith;

import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;

/**
 * Stubs one path on the WireMock container. Place it, as often as needed, next to any annotation that enables WireMock, for example
 * {@link EnableWireMockOnlyTest}, on a test class or on a test method. It can also be listed in {@link EnableTestContainers#wireMockConfig()}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
// Without an enabling annotation next to it, nothing else would notice the annotation and say that it has no WireMock container
@ExtendWith(JupiterContainersExtension.class)
@Repeatable(WireMockConfigs.class)
public @interface WireMockConfig {
  String path() default "/";

  int status() default 200;
}
