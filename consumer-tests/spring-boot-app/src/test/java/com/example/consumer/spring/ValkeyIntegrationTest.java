package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import io.github.mibrahimiti.containers.annotations.EnableValkeyOnlyTest;

/**
 * The Redis client of the application connects to the Valkey container without any configuration in the service.
 */
@SpringBootTest
@EnableValkeyOnlyTest
class ValkeyIntegrationTest {
  @Autowired
  private StringRedisTemplate redisTemplate;

  @Test
  void shouldStoreAndReadAValue() {
    redisTemplate.opsForValue().set("greeting", "hello");

    assertEquals("hello", redisTemplate.opsForValue().get("greeting"));
  }
}
