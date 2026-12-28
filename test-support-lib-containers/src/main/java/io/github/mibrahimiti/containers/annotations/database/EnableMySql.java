package io.github.mibrahimiti.containers.annotations.database;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts a MySQL container, the same as {@code @EnableTestContainers(ContainerType.MYSQL)}.
 * Next to other enabling annotations it adds its container to theirs, but not next to {@link EnableMariaDb} or {@link EnablePostgres}: they set the same
 * properties. The project needs the JDBC driver of MySQL, {@code com.mysql:mysql-connector-j}.
 *
 * @see EnableTestContainers
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@EnableTestContainers({ContainerType.MYSQL})
public @interface EnableMySql {
  /**
   * The image with its version, such as {@code mysql:8.4.13}. It wins over the setting {@code test-support-lib.images.mysql}, which counts for the
   * whole project. Without either, the version of the library runs.
   */
  String image() default "";
}
