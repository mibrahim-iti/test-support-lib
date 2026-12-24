package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import io.github.mibrahimiti.containers.annotations.FreshContainers;
import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;

/**
 * Four test classes extend this one. Each finds an empty Redis, whether containers are kept or not, because it asks for fresh containers. Without the
 * annotation a class would find the key of the one that ran before it when containers are kept.
 */
@SpringBootTest
@EnableRedis
@FreshContainers
abstract class FreshContainersCheck {
  @Autowired
  private StringRedisTemplate redisTemplate;

  @Test
  void shouldFindAnEmptyRedis() {
    assertNull(redisTemplate.opsForValue().get("left-behind"));

    redisTemplate.opsForValue().set("left-behind", "by the class that ran first");
  }
}
