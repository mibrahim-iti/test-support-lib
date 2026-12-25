package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageConsumer;
import jakarta.jms.Session;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jms.core.JmsTemplate;

import io.github.mibrahimiti.containers.annotations.messaging.EnableArtemis;

/**
 * With a transacted session the queue keeps the messages until the commit. A service that dies before it loses nothing: the next one gets the same messages.
 */
@SpringBootTest
@EnableArtemis
class MessagesSurviveACrashIntegrationTest {
  /**
   * Artemis waits this long for a client that is silent before it gives its messages to another one. The default is one minute.
   */
  private static final String FAST_DETECTION = "?connectionTTL=5000&clientFailureCheckPeriod=1000";
  private static final List<String> MESSAGES = List.of("message 1", "message 2", "message 3");
  private static final long RECEIVE_TIMEOUT_MILLIS = 30_000;

  @Autowired
  private ConnectionFactory connectionFactory;
  @Autowired
  private Environment environment;
  @Autowired
  private JmsTemplate jmsTemplate;

  @Test
  void shouldDeliverTheMessagesAgainWhenTheServiceDiesBeforeTheCommit() throws IOException, InterruptedException, JMSException {
    MESSAGES.forEach(message -> jmsTemplate.convertAndSend("crash", message));

    Process archiver = startArchiver("crash");
    try (BufferedReader output = archiver.inputReader()) {
      assertTrue(output.lines().anyMatch(ArchiverThatDies.BATCH_IS_READ::equals), "The archiver did not read the messages");
    } finally {
      archiver.destroyForcibly().waitFor();
    }

    assertEquals(MESSAGES, readAndCommit("crash"));
  }

  @Test
  void shouldNotDeliverTheMessagesAgainAfterTheCommit() throws JMSException {
    MESSAGES.forEach(message -> jmsTemplate.convertAndSend("commit", message));

    assertEquals(MESSAGES, readAndCommit("commit"));

    jmsTemplate.setReceiveTimeout(1_000);
    assertNull(jmsTemplate.receive("commit"));
  }

  private List<String> readAndCommit(String queue) throws JMSException {
    List<String> messages = new ArrayList<>();
    try (Connection connection = connectionFactory.createConnection();
        Session session = connection.createSession(true, Session.SESSION_TRANSACTED);
        MessageConsumer consumer = session.createConsumer(session.createQueue(queue))) {
      connection.start();
      while (messages.size() < MESSAGES.size()) {
        Message message = consumer.receive(RECEIVE_TIMEOUT_MILLIS);
        assertNotNull(message, "Only these messages came: " + messages);
        messages.add(message.getBody(String.class));
      }
      session.commit();
    }
    return messages;
  }

  /**
   * Starts the archiver in a JVM of its own, so that the test can kill it like a real crash does: without a goodbye to the broker.
   */
  private Process startArchiver(String queue) throws IOException {
    String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    String brokerUrl = environment.getRequiredProperty("spring.artemis.broker-url") + FAST_DETECTION;
    return new ProcessBuilder(java, "-classpath", System.getProperty("java.class.path"), ArchiverThatDies.class.getName(), brokerUrl,
        environment.getRequiredProperty("spring.artemis.user"), environment.getRequiredProperty("spring.artemis.password"), queue,
        String.valueOf(MESSAGES.size())).redirectErrorStream(true).start();
  }
}
