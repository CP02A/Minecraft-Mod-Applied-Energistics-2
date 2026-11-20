/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml.util.thread;

import appeng.shim.neoforged.fml.LogicalSide;

/**
 * Thread groups which belong to a {@link LogicalSide}.
 *
 * <p>AE2 shim: Like on NeoForge, the server thread (created by {@code MinecraftServer.spin}) runs in {@link #SERVER}, which the loader makes happen
 * (on Fabric: {@code appeng.fabric.mixin.hooks.MinecraftServerThreadGroupMixin}). Threads started from the server thread inherit the group.
 */
public final class SidedThreadGroups {

    /**
     * The sided thread group belonging to {@link LogicalSide#CLIENT}.
     */
    public static final SidedThreadGroup CLIENT = new SidedThreadGroup(LogicalSide.CLIENT);
    /**
     * The sided thread group belonging to {@link LogicalSide#SERVER}.
     */
    public static final SidedThreadGroup SERVER = new SidedThreadGroup(LogicalSide.SERVER);

    private SidedThreadGroups() {
    }
}
