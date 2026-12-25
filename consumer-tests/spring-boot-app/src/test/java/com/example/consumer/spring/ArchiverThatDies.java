package com.example.consumer.spring;

import jakarta.jms.Connection;
import jakarta.jms.JMSException;
import jakarta.jms.MessageConsumer;
import jakarta.jms.Session;

import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;

/**
 * A service that reads a batch of messages and never comes to its commit. {@link MessagesSurviveACrashIntegrationTest} runs it as a process of its own and
 * kills it.
 */
final class ArchiverThatDies {
  static final String BATCH_IS_READ = "The batch is read and not confirmed";

  private static final long RECEIVE_TIMEOUT_MILLIS = 10_000;

  private ArchiverThatDies() {
    throw new IllegalStateException();
  }

  public static void main(String[] arguments) throws InterruptedException, JMSException {
    String brokerUrl = arguments[0];
    String user = arguments[1];
    String password = arguments[2];
    String queue = arguments[3];
    int batchSize = Integer.parseInt(arguments[4]);

    try (ActiveMQConnectionFactory connectionFactory = new ActiveMQConnectionFactory(brokerUrl, user, password);
        Connection connection = connectionFactory.createConnection();
        Session session = connection.createSession(true, Session.SESSION_TRANSACTED);
        MessageConsumer consumer = session.createConsumer(session.createQueue(queue))) {
      connection.start();
      for (int count = 0; count < batchSize; count++) {
        if (consumer.receive(RECEIVE_TIMEOUT_MILLIS) == null) {
          throw new IllegalStateException("Only " + count + " messages came");
        }
      }
      System.out.println(BATCH_IS_READ);

      // Here a real service would upload the batch and commit. This one waits until the test kills it
      Thread.currentThread().join();
    }
  }
}
