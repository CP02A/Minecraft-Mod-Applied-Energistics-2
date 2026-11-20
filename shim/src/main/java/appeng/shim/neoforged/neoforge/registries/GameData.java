/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.registries;

import net.minecraft.core.IdMapper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * AE2 shim: Subset of NeoForge's {@code GameData}.
 */
public class GameData {

    private GameData() {
    }

    /**
     * {@return the block state id map} NeoForge rebuilds vanilla's {@link Block#BLOCK_STATE_REGISTRY} when the block registry is baked and returns that
     * map; on Fabric, vanilla's map is kept up to date by Fabric API's registry sync.
     */
    public static IdMapper<BlockState> getBlockStateIDMap() {
        return Block.BLOCK_STATE_REGISTRY;
    }
}
