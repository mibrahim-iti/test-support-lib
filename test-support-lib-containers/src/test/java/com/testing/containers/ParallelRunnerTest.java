package com.testing.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Test;

import com.testing.containers.services.ParallelRunner;

class ParallelRunnerTest {
  @Test
  void shouldDoNothingForNoTasks() {
    ParallelRunner.run(List.of());
  }

  @Test
  void shouldFinishTheOtherTasksWhenOneFails() {
    IllegalArgumentException failure = new IllegalArgumentException("failed on purpose");
    AtomicInteger finished = new AtomicInteger();
    List<Runnable> tasks = List.of(finished::incrementAndGet, () -> {
      throw failure;
    }, finished::incrementAndGet);

    assertSame(failure, assertThrowsExactly(IllegalArgumentException.class, () -> ParallelRunner.run(tasks)));
    assertEquals(2, finished.get());
  }

  @Test
  void shouldKeepTheInterruptWhenTheCallerIsInterrupted() {
    // The task is still running when the caller starts to wait, because a wait for a task that has already ended does not notice the interrupt
    Runnable slowTask = () -> LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(500));
    Thread.currentThread().interrupt();
    try {
      assertThrowsExactly(IllegalStateException.class, () -> ParallelRunner.run(List.of(slowTask)));
      assertTrue(Thread.currentThread().isInterrupted());
    } finally {
      // The flag must not leak into the tests that run after this one
      Thread.interrupted();
    }
  }

  @Test
  void shouldReportAnErrorOfATask() {
    Error error = new Error("failed on purpose");

    IllegalStateException reported = assertThrowsExactly(IllegalStateException.class, () -> ParallelRunner.run(List.of(() -> {
      throw error;
    })));

    assertSame(error, reported.getCause());
  }

  @Test
  void shouldRunTheTasksSideBySideOnVirtualThreads() {
    // Each task waits for the other one, so the two only end when they run at the same time
    CountDownLatch bothStarted = new CountDownLatch(2);
    Queue<Boolean> virtual = new ConcurrentLinkedQueue<>();
    Runnable task = () -> {
      virtual.add(Thread.currentThread().isVirtual());
      bothStarted.countDown();
      try {
        assertTrue(bothStarted.await(30, TimeUnit.SECONDS), "The other task did not start in time");
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException(e);
      }
    };

    ParallelRunner.run(List.of(task, task));

    assertEquals(List.of(true, true), List.copyOf(virtual));
  }
}
