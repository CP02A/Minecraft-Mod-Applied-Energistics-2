/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import net.minecraft.client.renderer.block.FluidModel;
import appeng.shim.neoforged.neoforge.client.fluid.FluidTintSource;
import appeng.shim.neoforged.neoforge.client.fluid.FluidTintSources;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: The {@code fluidTintSource} record component NeoForge puts into {@link FluidModel} in place of Vanilla's {@code tintSource},
 * injected as an interface.
 */
public interface IFluidModelExtension {

    /**
     * {@return the tint source of the fluid, adapted to a {@link FluidTintSource} if it is a plain block tint source}
     */
    @Nullable
    default FluidTintSource fluidTintSource() {
        return FluidTintSources.of(((FluidModel) (Object) this).tintSource());
    }
}
