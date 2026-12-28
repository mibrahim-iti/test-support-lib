package io.github.mibrahimiti.containers.internal.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Runs tasks side by side, each on a thread of its own, and waits until all of them have ended. It suits tasks that mostly wait, such as starting a
 * container: the caller then waits as long as the slowest task takes and not as long as all tasks take together.
 */
public final class ParallelRunner {
  private ParallelRunner() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Runs the tasks and returns when every task has ended. A task that fails does not stop the others. An interrupt of the calling thread does not end the
   * wait; the thread stays interrupted then.
   *
   * @return the tasks that failed, each with its failure, in the order of the tasks. Empty when no task failed
   */
  public static <T extends Runnable> Map<T, Throwable> failuresOf(List<T> tasks) {
    Assert.notNull(tasks, "tasks must not be null");

    List<CompletableFuture<Optional<Throwable>>> outcomes = tasks.stream()
        .map(task -> CompletableFuture.supplyAsync(() -> outcomeOf(task), ParallelRunner::startThread))
        .toList();
    Map<T, Throwable> failures = new LinkedHashMap<>();
    for (int i = 0; i < outcomes.size(); i++) {
      T task = tasks.get(i);
      // Unlike get(), join() goes on waiting after an interrupt and keeps the interrupt flag, so no task still runs when this method returns
      outcomes.get(i).join().ifPresent(failure -> failures.put(task, failure));
    }
    return failures;
  }

  private static Optional<Throwable> outcomeOf(Runnable task) {
    try {
      task.run();
      return Optional.empty();
    } catch (Throwable failure) {
      // Testcontainers also throws checked exceptions without declaring them
      return Optional.of(failure);
    }
  }

  private static void startThread(Runnable task) {
    Thread thread = new Thread(task, "parallel-runner");
    // A thread that a task starts inherits this, so none of them keeps the JVM alive
    thread.setDaemon(true);
    thread.start();
  }
}
