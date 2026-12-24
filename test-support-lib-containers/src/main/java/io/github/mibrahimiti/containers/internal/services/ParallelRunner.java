package io.github.mibrahimiti.containers.internal.services;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.springframework.util.Assert;

/**
 * Runs tasks side by side, each on a thread of its own, and waits until all of them have ended. It suits tasks that mostly wait, such as starting a
 * container: the caller then waits as long as the slowest task takes and not as long as all tasks take together.
 */
public final class ParallelRunner {
  private ParallelRunner() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Runs the tasks and returns when every task has ended. A task that fails does not stop the others.
   *
   * @throws IllegalStateException when a task failed, with the failure of the first such task in the list as its cause, or when the calling thread is
   *     interrupted while it waits
   */
  public static void run(List<Runnable> tasks) {
    Assert.notNull(tasks, "tasks must not be null");

    List<CompletableFuture<Void>> results = tasks.stream().map(task -> CompletableFuture.runAsync(task, ParallelRunner::startThread)).toList();
    Throwable firstFailure = null;
    for (CompletableFuture<Void> result : results) {
      try {
        // Unlike get(), join() goes on waiting after an interrupt and keeps the interrupt flag, so no task still runs when this method returns
        result.join();
      } catch (CompletionException e) {
        if (firstFailure == null) {
          firstFailure = e.getCause();
        }
      }
    }
    if (firstFailure != null) {
      throw new IllegalStateException("A task failed: " + firstFailure, firstFailure);
    }
    if (Thread.currentThread().isInterrupted()) {
      throw new IllegalStateException("Interrupted while the tasks were running");
    }
  }

  private static void startThread(Runnable task) {
    Thread thread = new Thread(task, "parallel-runner");
    // A thread that a task starts inherits this, so none of them keeps the JVM alive
    thread.setDaemon(true);
    thread.start();
  }
}
