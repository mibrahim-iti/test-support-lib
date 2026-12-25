package io.github.mibrahimiti.containers.annotations.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Starts an Apache Kafka container, the same as {@code @EnableTestContainers(ContainerType.KAFKA)}.
 * Next to other enabling annotations it adds its container to theirs.
 * <p>
 * It is not named {@code @EnableKafka}, because Spring for Apache Kafka has an annotation with that name. It switches on {@code @KafkaListener} and starts no
 * broker, so a test that imported the wrong one would compile and find no Kafka.
 *
 * @see EnableTestContainers
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
@EnableTestContainers({ContainerType.KAFKA})
public @interface EnableKafkaContainer {
  /**
   * The image with its version, such as {@code apache/kafka:4.3.2}. It wins over the setting {@code test-support-lib.images.kafka}, which counts for the
   * whole project. Without either, the version of the library runs.
   */
  String image() default "";
}
