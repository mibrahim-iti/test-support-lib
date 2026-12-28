package com.example.consumer.plain;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;

/**
 * An annotation that a team writes itself: the Redis version and the stubs of the team in one place. It needs nothing of Spring.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@EnableRedis(image = "redis:7.4.1")
@EnableWireMock
@WireMockStub(path = "/team")
@WireMockStub(path = "/team/closed", status = 503)
@interface TeamContainers {
}
