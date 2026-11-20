/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Work enqueued by mods during a parallel dispatched event, to be run serially once all mods have handled the event.
 *
 * <p>AE2 shim: FML's {@code DeferredWorkQueue}. Events are dispatched serially by the shim (see
 * {@link ModLoader#dispatchParallelEvent}), and the enqueued work runs on the thread calling {@link #runTasks()}, in enqueue order.
 */
public class DeferredWorkQueue {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeferredWorkQueue.class);

    private final String name;
    private final List<Task> tasks = new ArrayList<>();

    public DeferredWorkQueue(String name) {
        this.name = name;
    }

    /**
     * Runs all enqueued tasks and clears the queue. Failures are logged and complete the task's future exceptionally.
     */
    public void runTasks() {
        List<Task> toRun;
        synchronized (tasks) {
            toRun = new ArrayList<>(tasks);
            tasks.clear();
        }
        for (Task task : toRun) {
            try {
                task.runnable.run();
            } catch (Throwable t) {
                LOGGER.error("Mod {} encountered an error running deferred work for {}", task.owner.getModId(), name, t);
            }
        }
    }

    public CompletableFuture<Void> enqueueWork(ModContainer modInfo, Runnable work) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        add(modInfo, () -> {
            try {
                work.run();
                future.complete(null);
            } catch (Throwable t) {
                future.completeExceptionally(t);
                throw t;
            }
        });
        return future;
    }

    public <T> CompletableFuture<T> enqueueWork(ModContainer modInfo, Supplier<T> work) {
        CompletableFuture<T> future = new CompletableFuture<>();
        add(modInfo, () -> {
            try {
                future.complete(work.get());
            } catch (Throwable t) {
                future.completeExceptionally(t);
                throw t;
            }
        });
        return future;
    }

    private void add(ModContainer owner, Runnable runnable) {
        synchronized (tasks) {
            tasks.add(new Task(owner, runnable));
        }
    }

    private record Task(ModContainer owner, Runnable runnable) {
    }
}
