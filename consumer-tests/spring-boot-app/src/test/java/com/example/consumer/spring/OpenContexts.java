package com.example.consumer.spring;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ApplicationContextEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.ContextRefreshedEvent;

/**
 * Counts how many application contexts are open at the same time and writes the highest number to {@code target/open-contexts.txt}. Each open context has a
 * connection pool, listeners and threads of its own. Spring Boot finds this class through {@code META-INF/spring.factories}.
 */
public class OpenContexts implements ApplicationListener<ApplicationContextEvent> {
  private static final Path FILE = Path.of("target", "open-contexts.txt");
  private static int most;
  private static final Set<ApplicationContext> open = Collections.newSetFromMap(new IdentityHashMap<>());

  private static synchronized void count(ApplicationContextEvent event) {
    if (event instanceof ContextRefreshedEvent) {
      open.add(event.getApplicationContext());
    } else if (event instanceof ContextClosedEvent) {
      open.remove(event.getApplicationContext());
    }
    if (open.size() > most) {
      most = open.size();
      write(most);
    }
  }

  private static void write(int contexts) {
    try {
      Files.createDirectories(FILE.getParent());
      Files.writeString(FILE, String.valueOf(contexts));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Override
  public void onApplicationEvent(ApplicationContextEvent event) {
    count(event);
  }
}
