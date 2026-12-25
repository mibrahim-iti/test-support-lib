package io.github.mibrahimiti.containers.internal.common;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import org.springframework.util.Assert;

/**
 * Runs tasks side by side, each on a thread of its own, and waits until all of them have ended. It suits tasks that mostly wait, such as starting a
 * container: the caller then waits as long as the slowest task takes and not as long as all tasks take together.
 */
public final class ParallelRunner {
  private static final String TASKS_REQUIRED = "tasks must not be null";

  private ParallelRunner() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Runs the tasks and returns when every task has ended, also when the calling thread is interrupted while it waits; it stays interrupted then.
   *
   * @return what went wrong, in the order of the tasks. Empty when no task failed
   */
  public static List<Throwable> failuresOf(List<Runnable> tasks) {
    Assert.notNull(tasks, TASKS_REQUIRED);

    List<CompletableFuture<Optional<Throwable>>> outcomes = tasks.stream()
        .map(task -> CompletableFuture.supplyAsync(() -> outcomeOf(task), ParallelRunner::startThread))
        .toList();
    // Unlike get(), join() goes on waiting after an interrupt and keeps the interrupt flag, so no task still runs when this method returns
    return outcomes.stream().flatMap(outcome -> outcome.join().stream()).toList();
  }

  /**
   * Runs the tasks and returns when every task has ended. A task that fails does not stop the others.
   *
   * @throws IllegalStateException when a task failed, with the failure of the first such task in the list as its cause, or when the calling thread is
   *     interrupted while it waits
   */
  public static void run(List<Runnable> tasks) {
    Assert.notNull(tasks, TASKS_REQUIRED);

    failuresOf(tasks).stream().findFirst().ifPresent(failure -> {
      throw new IllegalStateException("A task failed: " + failure, failure);
    });
    if (Thread.currentThread().isInterrupted()) {
      throw new IllegalStateException("Interrupted while the tasks were running");
    }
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
