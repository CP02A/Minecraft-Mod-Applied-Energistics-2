/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiFunction;
import net.neoforged.bus.api.Event;
import appeng.shim.neoforged.fml.event.IModBusEvent;
import appeng.shim.neoforged.fml.event.lifecycle.ParallelDispatchEvent;

/**
 * AE2 shim: The subset of FML's mod loader used by the shared code.
 */
public final class ModLoader {

    private ModLoader() {
    }

    /**
     * Posts the event to the event bus of every mod using the shim.
     */
    public static <T extends Event & IModBusEvent> void postEvent(T event) {
        for (ModContainer container : ModList.get().getModContainers()) {
            container.getEventBus().post(event);
        }
    }

    /**
     * Dispatches an event to every mod with its own event instance, then runs the work the mods enqueued on the sync executor.
     *
     * <p>AE2 shim: FML posts the events in parallel on {@code parallelExecutor}; the shim posts them serially through that executor
     * (direct execution with {@link ModWorkManager}), which keeps the ordering guarantees: all events are handled before the
     * deferred work runs. {@code periodicTask} is run once after each step.
     */
    public static void dispatchParallelEvent(String name, Executor syncExecutor, Executor parallelExecutor, Runnable periodicTask,
          BiFunction<ModContainer, DeferredWorkQueue, ParallelDispatchEvent> eventConstructor) {
        DeferredWorkQueue workQueue = new DeferredWorkQueue(name);
        for (ModContainer container : ModList.get().getModContainers()) {
            CompletableFuture.runAsync(() -> container.getEventBus().post(eventConstructor.apply(container, workQueue)), parallelExecutor).join();
            periodicTask.run();
        }
        CompletableFuture.runAsync(workQueue::runTasks, syncExecutor).join();
        periodicTask.run();
    }
}
