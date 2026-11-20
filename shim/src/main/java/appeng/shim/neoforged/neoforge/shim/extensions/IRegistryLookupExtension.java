/*
 * Copyright (c) Mekanism contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import appeng.shim.neoforged.neoforge.registries.datamaps.DataMapType;
import appeng.shim.neoforged.neoforge.shim.DataMapStorage;

/**
 * AE2 shim: The data map accessor NeoForge patches into {@link HolderLookup.RegistryLookup}, injected as an interface.
 */
public interface IRegistryLookupExtension<T> {

    default <A> Map<ResourceKey<T>, A> getDataMap(DataMapType<T, A> type) {
        return DataMapStorage.getDataMap(type);
    }
}
