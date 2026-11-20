/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.common.extensions;

import net.minecraft.world.level.material.Fluid;
import appeng.shim.neoforged.neoforge.fluids.FluidType;
import appeng.shim.neoforged.neoforge.shim.ShimHooks;

/**
 * AE2 shim: Subset of NeoForge's {@code IFluidExtension}, injected into {@link Fluid}.
 */
public interface IFluidExtension {

    /**
     * {@return the fluid type of this fluid}
     */
    default FluidType getFluidType() {
        return ShimHooks.getFluidType((Fluid) this);
    }
}
