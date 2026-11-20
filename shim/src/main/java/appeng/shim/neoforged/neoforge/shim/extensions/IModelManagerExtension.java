/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import net.minecraft.client.resources.model.ModelManager;
import appeng.shim.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import appeng.shim.neoforged.neoforge.shim.ShimServices;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: The methods NeoForge patches into {@link ModelManager}, injected as an interface.
 */
public interface IModelManagerExtension {

    /**
     * {@return the baked standalone model registered with the given key, or {@code null} if it wasn't registered or failed to bake}
     */
    @Nullable
    default <T> T getStandaloneModel(StandaloneModelKey<T> modelKey) {
        return ShimServices.CLIENT.getStandaloneModels().get(modelKey);
    }
}
