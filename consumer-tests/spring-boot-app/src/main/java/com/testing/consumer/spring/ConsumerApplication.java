package com.testing.consumer.spring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * A service as small as it can be. Everything it needs comes from the auto-configuration of its starters: a data source, Redis, JMS and the AWS clients.
 */
@SpringBootApplication
public class ConsumerApplication {
  public static void main(String[] args) {
    SpringApplication.run(ConsumerApplication.class, args);
  }
}
