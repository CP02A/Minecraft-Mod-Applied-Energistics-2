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

    private CustomData self() {
        return (CustomData) (Object) this;
    }

    /**
     * {@return whether the custom data contains the given key}
     *
     * @implNote AE2 shim: vanilla's tag is private, so this checks a copy of it
     */
    default boolean contains(String key) {
        return self().copyTag().contains(key);
    }
}
