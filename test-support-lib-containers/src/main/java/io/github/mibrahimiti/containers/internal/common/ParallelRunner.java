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
  private ParallelRunner() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Runs the tasks and returns when every task has ended. A task that fails does not stop the others. An interrupt of the calling thread does not end the
   * wait; the thread stays interrupted then.
   *
   * @return the tasks that failed, in the order of the tasks. Empty when no task failed
   */
  public static <T extends Runnable> List<Failure<T>> failuresOf(List<T> tasks) {
    Assert.notNull(tasks, "tasks must not be null");

    List<CompletableFuture<Optional<Failure<T>>>> outcomes = tasks.stream()
        .map(task -> CompletableFuture.supplyAsync(() -> outcomeOf(task), ParallelRunner::startThread))
        .toList();
    // Unlike get(), join() goes on waiting after an interrupt and keeps the interrupt flag, so no task still runs when this method returns
    return outcomes.stream().flatMap(outcome -> outcome.join().stream()).toList();
  }

  private static <T extends Runnable> Optional<Failure<T>> outcomeOf(T task) {
    try {
      task.run();
      return Optional.empty();
    } catch (Throwable failure) {
      // Testcontainers also throws checked exceptions without declaring them
      return Optional.of(new Failure<>(task, failure));
    }
  }

  private static void startThread(Runnable task) {
    Thread thread = new Thread(task, "parallel-runner");
    // A thread that a task starts inherits this, so none of them keeps the JVM alive
    thread.setDaemon(true);
    thread.start();
  }

  /**
   * A task that failed, and why.
   */
  public record Failure<T extends Runnable>(T task, Throwable cause) {
    public Failure {
      Assert.notNull(task, "task must not be null");
      Assert.notNull(cause, "cause must not be null");
    }
  }
}
