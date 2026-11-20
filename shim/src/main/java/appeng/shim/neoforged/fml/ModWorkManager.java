/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml;

import java.util.concurrent.Executor;

/**
 * AE2 shim: FML's executors for mod loading work. The shim dispatches mod events serially on the calling thread, so both executors
 * run their tasks directly.
 */
public class ModWorkManager {
    private static final Executor DIRECT = Runnable::run;

    /**
     * {@return the executor for work that has to run on the main (loading) thread}
     */
    public static Executor syncExecutor() {
        return DIRECT;
    }

    /**
     * {@return the executor FML uses to dispatch events to mods in parallel} The shim runs the work directly.
     */
    public static Executor parallelExecutor() {
        return DIRECT;
    }
}
