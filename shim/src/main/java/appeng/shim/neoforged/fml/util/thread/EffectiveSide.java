/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml.util.thread;

import appeng.shim.neoforged.fml.LogicalSide;
import appeng.shim.neoforged.neoforge.shim.ShimServices;

/**
 * AE2 shim: Determines the logical side from the current thread.
 */
public class EffectiveSide {

    public static LogicalSide get() {
        return ShimServices.BACKEND.isOnServerThread() ? LogicalSide.SERVER : LogicalSide.CLIENT;
    }
}
