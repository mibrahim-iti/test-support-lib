package com.example.consumer.jpa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * A service with one entity and one repository of Spring Data JPA.
 */
@SpringBootApplication
public class JpaConsumerApplication {
  public static void main(String[] args) {
    SpringApplication.run(JpaConsumerApplication.class, args);
  }
}
