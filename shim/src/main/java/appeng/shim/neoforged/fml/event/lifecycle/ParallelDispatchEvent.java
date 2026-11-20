/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml.event.lifecycle;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import appeng.shim.neoforged.fml.DeferredWorkQueue;
import appeng.shim.neoforged.fml.ModContainer;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: Lifecycle events that FML dispatches in parallel. The loader dispatches them serially. Events created with a
 * {@link DeferredWorkQueue} (see {@link appeng.shim.neoforged.fml.ModLoader#dispatchParallelEvent}) enqueue their work there, it runs
 * once every mod handled the event; events created without one run enqueued work immediately.
 */
public abstract class ParallelDispatchEvent extends ModLifecycleEvent {

    @Nullable
    private final DeferredWorkQueue workQueue;

    public ParallelDispatchEvent(ModContainer container) {
        this(container, null);
    }

    public ParallelDispatchEvent(ModContainer container, @Nullable DeferredWorkQueue workQueue) {
        super(container);
        this.workQueue = workQueue;
    }

    public CompletableFuture<Void> enqueueWork(Runnable work) {
        if (workQueue != null) {
            return workQueue.enqueueWork(getContainer(), work);
        }
        work.run();
        return CompletableFuture.completedFuture(null);
    }

    public <T> CompletableFuture<T> enqueueWork(Supplier<T> work) {
        if (workQueue != null) {
            return workQueue.enqueueWork(getContainer(), work);
        }
        return CompletableFuture.completedFuture(work.get());
    }
}
