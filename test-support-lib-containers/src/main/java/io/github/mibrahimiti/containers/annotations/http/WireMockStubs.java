package io.github.mibrahimiti.containers.annotations.http;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.extension.ExtendWith;

import io.github.mibrahimiti.containers.internal.extensions.JupiterContainersExtension;

/**
 * Holds several {@link WireMockStub} annotations on one class or method. Java adds it when {@link WireMockStub} is repeated.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@ExtendWith(JupiterContainersExtension.class)
public @interface WireMockStubs {
  WireMockStub[] value();
}
