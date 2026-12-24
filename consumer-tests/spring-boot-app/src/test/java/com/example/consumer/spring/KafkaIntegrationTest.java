package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import io.github.mibrahimiti.containers.annotations.messaging.EnableKafkaContainer;

/**
 * The Kafka client of the application connects to the container without any configuration in the service.
 */
@SpringBootTest
@EnableKafkaContainer
class KafkaIntegrationTest {
  @Autowired
  private ConsumerFactory<String, String> consumerFactory;
  @Autowired
  private KafkaTemplate<String, String> kafkaTemplate;

  @Test
  void shouldSendAndReceiveAMessage() throws Exception {
    // A template that reads as well needs the consumers of the application
    kafkaTemplate.setConsumerFactory(consumerFactory);

    RecordMetadata sent = kafkaTemplate.send("orders", "order 1").get(30, TimeUnit.SECONDS).getRecordMetadata();

    ConsumerRecord<String, String> received = kafkaTemplate.receive(sent.topic(), sent.partition(), sent.offset());
    assertEquals("order 1", received.value());
  }
}
