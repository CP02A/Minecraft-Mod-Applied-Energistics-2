/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.client.extensions;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * AE2 shim: Subset of NeoForge's {@code IBlockEntityRendererExtension} containing the methods used by the shared code.
 */
public interface IBlockEntityRendererExtension<T extends BlockEntity> {
    /**
     * Return an {@link AABB} that controls the visible scope of this {@link BlockEntityRenderer}.
     * Defaults to the unit cube at the given position. {@link AABB#INFINITE} can be used to declare the BER
     * should be visible everywhere.
     *
     * @return an appropriately sized {@link AABB} for the {@link BlockEntityRenderer}
     * @apiNote AE2 shim: Not called on Fabric, on purpose. NeoForge adds frustum culling of block entities with this box
     *          ({@code BlockEntityRenderDispatcher#tryExtractRenderState}); vanilla only culls them with their chunk section, so
     *          every block entity a larger box would keep visible is rendered anyway. Hooking it would add culling (and require
     *          NeoForge's box overrides of the vanilla renderers).
     */
    default AABB getRenderBoundingBox(T blockEntity) {
        return new AABB(blockEntity.getBlockPos());
    }
}
