/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml.event.lifecycle;

import appeng.shim.neoforged.fml.ModContainer;

/**
 * AE2 shim: Equivalent of FML's FMLDedicatedServerSetupEvent, fired by the loader.
 */
public class FMLDedicatedServerSetupEvent extends ParallelDispatchEvent {

    public FMLDedicatedServerSetupEvent(ModContainer container) {
        super(container);
    }
}
