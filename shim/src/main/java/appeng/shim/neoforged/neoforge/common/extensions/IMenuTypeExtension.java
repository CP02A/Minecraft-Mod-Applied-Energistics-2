/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.common.extensions;

import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import appeng.shim.neoforged.neoforge.network.IContainerFactory;

/**
 * AE2 shim: Subset of NeoForge's {@code IMenuTypeExtension} containing the methods used by the shared code. It is not injected into
 * {@link MenuType}; the client creates menus with additional data through {@code appeng.fabric.shim.AdvancedMenuOpening}, which passes it to
 * the menu type's {@link IContainerFactory}.
 */
public interface IMenuTypeExtension<T> {
    /**
     * Use this method to create a menu type that uses additional data sent by the server when it creates
     * the client-side instances of its menus.
     *
     * @see IMenuProviderExtension#writeClientSideData(net.minecraft.server.level.ServerPlayer, AbstractContainerMenu, net.minecraft.network.RegistryFriendlyByteBuf)
     * @see IPlayerExtension#openMenu(net.minecraft.world.MenuProvider, java.util.function.Consumer)
     */
    static <T extends AbstractContainerMenu> MenuType<T> create(IContainerFactory<T> factory) {
        return new MenuType<>(factory, FeatureFlags.DEFAULT_FLAGS);
    }
}
