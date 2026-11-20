/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.common.extensions;

import net.minecraft.world.level.material.FluidState;
import appeng.shim.neoforged.neoforge.fluids.FluidType;

/**
 * AE2 shim: Subset of NeoForge's {@code IFluidStateExtension}, injected into {@link FluidState}.
 */
public interface IFluidStateExtension {

    /**
     * {@return the fluid type of this state's fluid}
     */
    default FluidType getFluidType() {
        return ((FluidState) this).getType().getFluidType();
    }
}
