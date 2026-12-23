package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jms.core.JmsTemplate;

import io.github.mibrahimiti.containers.annotations.EnableArtemisOnlyTest;

/**
 * The JMS client of the application connects to the Artemis container without any configuration in the service.
 */
@SpringBootTest
@EnableArtemisOnlyTest
class ArtemisIntegrationTest {
  private static final long RECEIVE_TIMEOUT_MILLIS = 10_000;

  @Autowired
  private JmsTemplate jmsTemplate;

  @Test
  void shouldSendAndReceiveAMessage() {
    jmsTemplate.setReceiveTimeout(RECEIVE_TIMEOUT_MILLIS);

    jmsTemplate.convertAndSend("orders", "order 1");

    assertEquals("order 1", jmsTemplate.receiveAndConvert("orders"));
  }
}
