/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim;

import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import appeng.shim.neoforged.neoforge.common.extensions.IMenuProviderExtension;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: Implements NeoForge's {@code IPlayerExtension#openMenu(MenuProvider, Consumer)}: wraps a menu provider to write the extra data after the
 * provider's own {@link IMenuProviderExtension#writeClientSideData(ServerPlayer, AbstractContainerMenu, RegistryFriendlyByteBuf)}, and forwards
 * everything else to it.
 */
public final class ExtraDataMenuProvider implements MenuProvider, IMenuProviderExtension {

    private final MenuProvider delegate;
    private final Consumer<RegistryFriendlyByteBuf> extraDataWriter;

    public ExtraDataMenuProvider(MenuProvider delegate, Consumer<RegistryFriendlyByteBuf> extraDataWriter) {
        this.delegate = delegate;
        this.extraDataWriter = extraDataWriter;
    }

    private IMenuProviderExtension delegateExtension() {
        //MenuProvider implements IMenuProviderExtension at runtime (interface injection)
        return (IMenuProviderExtension) delegate;
    }

    @Override
    public Component getDisplayName() {
        return delegate.getDisplayName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return delegate.createMenu(containerId, inventory, player);
    }

    @Override
    public boolean shouldTriggerClientSideContainerClosingOnOpen() {
        return delegateExtension().shouldTriggerClientSideContainerClosingOnOpen();
    }

    @Override
    public void writeClientSideData(ServerPlayer player, AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        delegateExtension().writeClientSideData(player, menu, buffer);
        extraDataWriter.accept(buffer);
    }
}
