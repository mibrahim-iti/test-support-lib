package io.github.mibrahimiti.containers.annotations.http;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.extension.ExtendWith;

import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;

/**
 * Stubs one path on the WireMock container. Place it, as often as needed, next to any annotation that enables WireMock, for example
 * {@link EnableWireMock}, on a test class or on a test method.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
// Without an enabling annotation next to it, nothing else would notice the annotation and say that it has no WireMock container
@ExtendWith(JupiterContainersExtension.class)
@Repeatable(WireMockStubs.class)
public @interface WireMockStub {
  String path() default "/";

  int status() default 200;
}
