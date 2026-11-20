/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml;

import java.util.List;
import java.util.Optional;
import appeng.shim.neoforged.neoforgespi.language.IModInfo;
import org.jspecify.annotations.Nullable;
import appeng.shim.neoforged.neoforgespi.language.ModFileScanData;

/**
 * AE2 shim: The subset of FML's mod list used by the shared code, backed by the loader.
 */
public abstract class ModList {

    private static volatile @Nullable ModList instance;

    protected ModList() {
        instance = this;
    }

    /**
     * {@return the mod list, or {@code null} if the loader has not started constructing the mods yet (like on FML)}
     * <p>
     * AE2 shim: The loader's mod list registers itself when it is created. Code running before that (mixin config plugins, which must not load the
     * shim's backends and with them Minecraft classes) falls back to {@link appeng.shim.neoforged.fml.loading.FMLLoader}, as on FML.
     */
    public static ModList get() {
        return instance;
    }

    public abstract boolean isLoaded(String modId);

    /**
     * {@return the container of the given mod, only present for mods that use the shim}
     */
    public abstract Optional<? extends ModContainer> getModContainerById(String modId);

    /**
     * {@return the containers of all mods that use the shim}
     */
    public abstract List<? extends ModContainer> getModContainers();

    public abstract List<IModInfo> getMods();

    /**
     * {@return the annotation scan data of the mods that use the shim}
     */
    public abstract List<ModFileScanData> getAllScanData();

    public int size() {
        return getMods().size();
    }
}
