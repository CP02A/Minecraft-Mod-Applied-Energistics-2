/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml.loading;

import java.util.List;
import appeng.shim.neoforged.fml.loading.moddiscovery.ModInfo;

/**
 * AE2 shim: The subset of FML's list of the mods being loaded, available before any mod is constructed (unlike
 * {@link appeng.shim.neoforged.fml.ModList}). Backed by the loader.
 */
public class LoadingModList {

    private final List<ModInfo> mods;

    LoadingModList(List<ModInfo> mods) {
        this.mods = List.copyOf(mods);
    }

    public static LoadingModList get() {
        return FMLLoader.getCurrent().getLoadingModList();
    }

    /**
     * {@return all loaded mods}
     */
    public List<ModInfo> getMods() {
        return mods;
    }
}
