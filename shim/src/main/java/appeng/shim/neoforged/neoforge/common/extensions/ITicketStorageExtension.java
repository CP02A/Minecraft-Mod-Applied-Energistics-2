/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.common.extensions;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.TicketStorage;
import appeng.shim.neoforged.neoforge.common.world.chunk.ForcedChunkManager.TicketTracker;
import appeng.shim.neoforged.neoforge.shim.ShimHooks;

/**
 * AE2 shim: The owner tracked forced chunks NeoForge patches into {@link TicketStorage}, injected as an interface.
 */
public interface ITicketStorageExtension {

    default TicketTracker<BlockPos> getBlockForcedChunks() {
        return ShimHooks.getForcedChunks((TicketStorage) this).blocks();
    }

    default TicketTracker<UUID> getEntityForcedChunks() {
        return ShimHooks.getForcedChunks((TicketStorage) this).entities();
    }
}
