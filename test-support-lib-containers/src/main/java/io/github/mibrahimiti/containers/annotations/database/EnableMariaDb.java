package io.github.mibrahimiti.containers.annotations.database;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts a MariaDB container, the same as {@code @EnableTestContainers(ContainerType.MARIADB)}.
 * Next to other enabling annotations it adds its container to theirs, but not next to {@link EnableMySql} or {@link EnablePostgres}: they set the same
 * properties. The project needs the JDBC driver of MariaDB, {@code org.mariadb.jdbc:mariadb-java-client}.
 *
 * @see EnableTestContainers
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@EnableTestContainers({ContainerType.MARIADB})
public @interface EnableMariaDb {
  /**
   * The image with its version, such as {@code mariadb:11.8.10}. It wins over the setting {@code test-support-lib.images.mariadb}, which counts for the
   * whole project. Without either, the version of the library runs.
   */
  String image() default "";
}
