package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;

import io.github.mibrahimiti.containers.annotations.messaging.EnableKafkaContainer;

/**
 * A listener of the application receives what is sent to the container. The setting for the offset lets it read a message that was sent before it was ready.
 */
@SpringBootTest(properties = "spring.kafka.consumer.auto-offset-reset=earliest")
@EnableKafkaContainer
class KafkaListenerIntegrationTest {
  @Autowired
  private KafkaTemplate<String, String> kafkaTemplate;
  @Autowired
  private PaymentListener listener;

  @Test
  void shouldHandTheMessageToTheListener() throws InterruptedException {
    kafkaTemplate.send("payments", "payment 1");

    assertEquals("payment 1", listener.received.poll(30, TimeUnit.SECONDS));
  }

  static class PaymentListener {
    private final BlockingQueue<String> received = new LinkedBlockingQueue<>();

    @KafkaListener(topics = "payments", groupId = "accounting")
    void receive(String payment) {
      received.add(payment);
    }
  }

  @TestConfiguration
  static class ListenerConfiguration {
    // The beans of this project are lazy, and a listener has to be there before anybody asks for it
    @Bean
    @Lazy(false)
    PaymentListener paymentListener() {
      return new PaymentListener();
    }
  }
}
