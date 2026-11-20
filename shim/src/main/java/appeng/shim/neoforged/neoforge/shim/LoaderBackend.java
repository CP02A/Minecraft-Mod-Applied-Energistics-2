/*
 * Copyright (c) Mekanism contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim;

import java.nio.file.Path;
import java.util.List;
import appeng.shim.neoforged.api.distmarker.Dist;
import appeng.shim.neoforged.fml.loading.moddiscovery.ModInfo;

/**
 * Information about the loader and the loaded mods, backing the shim's {@link appeng.shim.neoforged.fml.loading.FMLLoader}.
 * <p>
 * Unlike the other backends this one is usable before the game starts (mixin config plugins call it while mixins are being prepared), so it is loaded
 * on its own rather than through {@link ShimServices}, and its implementation must not load any Minecraft classes.
 */
public interface LoaderBackend {

    /**
     * {@return the physical distribution the game is running on}
     */
    Dist getDist();

    /**
     * {@return {@code true} if the game is running in production, {@code false} in a development environment}
     */
    boolean isProduction();

    /**
     * {@return the game directory}
     */
    Path getGameDir();

    /**
     * {@return all loaded mods (not only those using the shim)}
     */
    List<ModInfo> getMods();
}
