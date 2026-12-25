package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;

/**
 * One test that needs another version of Redis than the rest of the project, for example the one that runs in production.
 */
@SpringBootTest
@EnableRedis(image = "redis:7.4.1")
class OlderRedisIntegrationTest {
  @Autowired
  private StringRedisTemplate redisTemplate;

  @Test
  void shouldRunTheVersionOfTheAnnotation() {
    Properties server = redisTemplate.execute((RedisCallback<Properties>) connection -> connection.serverCommands().info("server"));

    assertEquals("7.4.1", server.getProperty("redis_version"));
  }
}
