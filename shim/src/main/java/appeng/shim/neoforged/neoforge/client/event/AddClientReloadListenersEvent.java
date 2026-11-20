/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.client.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.neoforged.bus.api.Event;
import appeng.shim.neoforged.fml.event.IModBusEvent;

/**
 * Fired to register client side reload listeners.
 *
 * <p>AE2 shim: Fired once by the loader during initialization; the listeners are then registered with the loader's resource reload system.
 * Dependencies between listeners are passed on to the loader's resource reload system (see {@link #getDependencies()}).
 */
public class AddClientReloadListenersEvent extends Event implements IModBusEvent {

    private final Map<Identifier, PreparableReloadListener> listeners = new LinkedHashMap<>();

    public AddClientReloadListenersEvent() {
    }

    public void addListener(Identifier key, PreparableReloadListener listener) {
        if (this.listeners.containsKey(key) || this.listeners.containsValue(listener)) {
            throw new IllegalArgumentException("Attempted to register two reload listeners for the same key: " + key);
        }
        this.listeners.put(key, listener);
    }

    private final List<Map.Entry<Identifier, Identifier>> dependencies = new ArrayList<>();

    /**
     * Adds a new dependency entry, such that {@code first} must run before {@code second}.
     *
     * <p>AE2 shim: Recorded and applied by the loader (Fabric's listener ordering). Vanilla listener keys are in
     * {@link appeng.shim.neoforged.neoforge.client.resources.VanillaClientListeners}.
     */
    public void addDependency(Identifier first, Identifier second) {
        this.dependencies.add(Map.entry(first, second));
    }

    /**
     * @apiNote AE2 shim: Used by the loader to order the listeners; each entry's key must run before its value.
     */
    public List<Map.Entry<Identifier, Identifier>> getDependencies() {
        return Collections.unmodifiableList(this.dependencies);
    }

    /**
     * @apiNote AE2 shim: Used by the loader to register the listeners.
     */
    public Map<Identifier, PreparableReloadListener> getListeners() {
        return Collections.unmodifiableMap(this.listeners);
    }
}
