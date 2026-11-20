/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.common.extensions;

import java.util.OptionalInt;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import appeng.shim.neoforged.neoforge.common.NeoForgeMod;
import appeng.shim.neoforged.neoforge.common.util.FakePlayer;
import appeng.shim.neoforged.neoforge.network.IContainerFactory;
import appeng.shim.neoforged.neoforge.shim.ExtraDataMenuProvider;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: Subset of NeoForge's {@code IPlayerExtension} containing the methods used by the shared code.
 */
public interface IPlayerExtension {
    private Player self() {
        return (Player) this;
    }

    /**
     * Request to open a GUI on the client, from the server
     * <p>
     * Refer to {@link IMenuTypeExtension#create(IContainerFactory)} for creating a {@link MenuType} that can consume the
     * extra data sent to the client by this method.
     * <p>
     * Use {@link #openMenu(MenuProvider, Consumer)} if you need to send additional data, or
     * {@link IMenuProviderExtension#writeClientSideData(ServerPlayer, AbstractContainerMenu, RegistryFriendlyByteBuf)}.
     *
     * @param menuProvider A supplier of container properties including the registry name of the container
     * @param pos          A block pos, which will be encoded into the additional data for this request
     */
    default OptionalInt openMenu(@Nullable MenuProvider menuProvider, BlockPos pos) {
        return openMenu(menuProvider, buf -> buf.writeBlockPos(pos));
    }

    /**
     * Request to open a GUI on the client, from the server
     * <p>
     * Refer to {@link IMenuTypeExtension#create(IContainerFactory)} for creating a {@link MenuType} that can consume the
     * extra data sent to the client by this method.
     * <p>
     * The maximum size for #extraDataWriter is 32600 bytes.
     *
     * <p>AE2 shim: NeoForge patches this into {@code ServerPlayer#openMenu}; here the extra data writer is appended to the provider's
     * {@link IMenuProviderExtension#writeClientSideData(ServerPlayer, AbstractContainerMenu, RegistryFriendlyByteBuf)} and vanilla's
     * {@code ServerPlayer#openMenu(MenuProvider)} is used, which sends it (see {@code appeng.fabric.mixin.hooks.ServerPlayerMixin}).
     *
     * @param menuProvider    A supplier of container properties including the registry name of the container
     * @param extraDataWriter Consumer to write any additional data the GUI needs.
     *                        This data is written after {@link IMenuProviderExtension#writeClientSideData(ServerPlayer, AbstractContainerMenu, RegistryFriendlyByteBuf)}.
     * @return The window ID of the opened GUI, or empty if the GUI could not be opened
     */
    default OptionalInt openMenu(@Nullable MenuProvider menuProvider, @Nullable Consumer<RegistryFriendlyByteBuf> extraDataWriter) {
        if (menuProvider != null && self() instanceof ServerPlayer serverPlayer) {
            return serverPlayer.openMenu(extraDataWriter == null ? menuProvider : new ExtraDataMenuProvider(menuProvider, extraDataWriter));
        }
        return OptionalInt.empty();
    }

    /**
     * {@return whether this player is a fake player, such as {@link FakePlayer}}
     */
    default boolean isFakePlayer() {
        return false;
    }
}
