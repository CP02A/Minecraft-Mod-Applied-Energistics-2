/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.registries;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import appeng.shim.neoforged.neoforge.registries.callback.RegistryCallback;
import appeng.shim.neoforged.neoforge.registries.datamaps.DataMapType;
import appeng.shim.neoforged.neoforge.shim.ShimServices;
import appeng.shim.neoforged.neoforge.shim.DataMapStorage;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: Subset of NeoForge's {@code IRegistryExtension}, injected into {@link Registry}.
 */
public interface IRegistryExtension<T> extends appeng.shim.neoforged.neoforge.shim.extensions.IRegistryLookupExtension<T> {

    /**
     * {@return the key of the given element, or {@code null} if it is not registered}
     */
    @SuppressWarnings("unchecked")
    default @Nullable Identifier getKeyOrNull(T element) {
        return ((Registry<T>) this).getKey(element);
    }

    /**
     * Adds a callback to this registry.
     * <p>
     * Add callbacks are called for entries registered afterwards, bake callbacks once registration has completed. AE2 shim: clear callbacks are
     * never called, as Fabric doesn't clear registries.
     *
     * @param callback the callback to add
     */
    @SuppressWarnings("unchecked")
    default void addCallback(RegistryCallback<T> callback) {
        ShimServices.BACKEND.addRegistryCallback((Registry<T>) this, callback);
    }

    /**
     * Adds a lambda-implemented callback to this registry.
     *
     * @param type     the type of the callback to add
     * @param callback the callback to add
     */
    default <C extends RegistryCallback<T>> void addCallback(Class<C> type, C callback) {
        addCallback(callback);
    }

    // AE2 shim: getDataMap is inherited from IRegistryLookupExtension, as registries are also registry lookups (which would otherwise have
    // conflicting default methods)

    /**
     * {@return the data map value attached to the given key, or {@code null} if there is none}
     */
    default <A> @Nullable A getData(DataMapType<T, A> type, ResourceKey<T> key) {
        return DataMapStorage.getData(type, key);
    }
}
