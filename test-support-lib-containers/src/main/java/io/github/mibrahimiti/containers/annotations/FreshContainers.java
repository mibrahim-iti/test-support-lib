package io.github.mibrahimiti.containers.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Asks for containers that no earlier test class has used. Place it next to an annotation that enables containers, on a test class or on a test method.
 * <p>
 * It matters only when containers are kept between test classes, see {@code test-support-lib.keep-containers}: a kept container of a type this class asks
 * for is stopped and a new one is started, and every Spring application context that was built with the old container is discarded. Without kept containers
 * every test class gets new containers anyway.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
public @interface FreshContainers {
}
