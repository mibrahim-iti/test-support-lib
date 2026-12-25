package com.example.consumer.plain;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.core.annotation.AliasFor;

import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;

/**
 * An annotation that a team writes itself: the Redis version of the team in one place, which a single test can still change. {@code @AliasFor} is in
 * {@code spring-core}, which the library brings along, so the project needs no Spring for it.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@EnableRedis
@interface TeamRedis {
  @AliasFor(annotation = EnableRedis.class, attribute = "image")
  String version() default "redis:7.4.1";
}
