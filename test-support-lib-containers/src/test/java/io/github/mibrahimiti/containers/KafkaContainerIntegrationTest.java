package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import io.github.mibrahimiti.containers.annotations.messaging.EnableKafkaContainer;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.ContainerProperties;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * A real client sends a message to the container and reads it back.
 */
@EnableKafkaContainer
class KafkaContainerIntegrationTest {
  @Test
  void shouldAnnounceOnlyTheAddress() {
    String address = ContainerRegistry.getKafka().getBootstrapServers();

    assertEquals(Map.of("spring.kafka.bootstrap-servers", address), ContainerProperties.of(ContainerType.KAFKA));
    assertEquals(address, System.getProperty("spring.kafka.bootstrap-servers"));
  }

  @Test
  @Timeout(60)
  void shouldReadWhatWasSent() throws Exception {
    String address = ContainerRegistry.getKafka().getBootstrapServers();
    Map<String, Object> producerSettings = Map.of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, address);
    try (Producer<String, String> producer = new KafkaProducer<>(producerSettings, new StringSerializer(), new StringSerializer())) {
      producer.send(new ProducerRecord<>("orders", "order 1")).get(30, TimeUnit.SECONDS);
    }

    Map<String, Object> consumerSettings = Map.of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, address,
        ConsumerConfig.GROUP_ID_CONFIG, "invoices",
        ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
    try (Consumer<String, String> consumer = new KafkaConsumer<>(consumerSettings, new StringDeserializer(), new StringDeserializer())) {
      consumer.subscribe(List.of("orders"));
      ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(1));
      while (records.isEmpty()) {
        records = consumer.poll(Duration.ofSeconds(1));
      }

      assertEquals("order 1", records.iterator().next().value());
    }
  }
}
