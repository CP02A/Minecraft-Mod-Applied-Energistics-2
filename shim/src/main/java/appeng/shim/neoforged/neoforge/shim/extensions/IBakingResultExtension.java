/*
 * Copyright (c) Mekanism contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import net.minecraft.client.resources.model.ModelBakery;
import appeng.shim.neoforged.neoforge.client.model.standalone.StandaloneModelLoader;
import appeng.shim.neoforged.neoforge.shim.ShimServices;

/**
 * AE2 shim: The standalone models NeoForge adds to {@link ModelBakery.BakingResult}, injected as an interface.
 */
public interface IBakingResultExtension {

    default StandaloneModelLoader.BakedModels standaloneModels() {
        return ShimServices.CLIENT.getStandaloneModels();
    }
}
