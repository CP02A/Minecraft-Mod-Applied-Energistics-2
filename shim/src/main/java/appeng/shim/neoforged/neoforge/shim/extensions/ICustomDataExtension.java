/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import net.minecraft.world.item.component.CustomData;

/**
 * AE2 shim: The methods NeoForge patches directly into {@link CustomData}, injected as an interface.
 */
public interface ICustomDataExtension {

    /**
     * {@return whether the custom data contains the given key}
     */
    default boolean contains(String key) {
        // AE2 shim: NeoForge checks its private tag directly, vanilla only exposes a copy
        return ((CustomData) (Object) this).copyTag().contains(key);
    }
}
