package com.testing.containers.internal.services;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Runs tasks side by side, each on a virtual thread of its own, and waits until all of them have ended. It suits tasks that mostly wait, such as starting a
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
    try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
      List<Future<?>> results = new ArrayList<>();
      for (Runnable task : tasks) {
        results.add(executor.submit(task));
      }
      for (Future<?> result : results) {
        result.get();
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while the tasks were running", e);
    } catch (ExecutionException e) {
      throw new IllegalStateException("A task failed: " + e.getCause(), e.getCause());
    }
  }
}
