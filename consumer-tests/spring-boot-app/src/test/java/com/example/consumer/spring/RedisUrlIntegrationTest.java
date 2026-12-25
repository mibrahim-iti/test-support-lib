package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;

/**
 * The application names its Redis server in a URL, and Spring Boot does not look at host and port then. The test must still use the container, and the
 * database that the URL asks for.
 */
@SpringBootTest(properties = "spring.data.redis.url=redis://user:secret@redis.example.invalid:6379/2")
@EnableRedis
class RedisUrlIntegrationTest {
  @Autowired
  private StringRedisTemplate redisTemplate;

  @Test
  void shouldStoreAndReadAValueInTheContainer() {
    redisTemplate.opsForValue().set("greeting", "hello");

    assertEquals("hello", redisTemplate.opsForValue().get("greeting"));
    assertEquals(2, assertInstanceOf(LettuceConnectionFactory.class, redisTemplate.getConnectionFactory()).getDatabase());
  }
}
