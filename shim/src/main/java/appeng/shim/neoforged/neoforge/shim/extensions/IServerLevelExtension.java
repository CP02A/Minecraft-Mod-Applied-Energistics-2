/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import appeng.shim.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import appeng.shim.neoforged.neoforge.shim.ShimHooks;

/**
 * AE2 shim: The methods NeoForge patches directly into {@link ServerLevel}, injected as an interface.
 */
public interface IServerLevelExtension {

    /**
     * Register a listener for capability invalidation.
     *
     * @see ICapabilityInvalidationListener
     */
    default void registerCapabilityListener(BlockPos pos, ICapabilityInvalidationListener listener) {
        ShimHooks.registerCapabilityListener((ServerLevel) this, pos, listener);
    }
}
