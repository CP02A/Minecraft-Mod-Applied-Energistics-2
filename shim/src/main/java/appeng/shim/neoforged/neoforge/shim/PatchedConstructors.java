/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import appeng.shim.neoforged.neoforge.network.connection.ConnectionType;

/**
 * AE2 shim: Static replacements of the constructors NeoForge patches into vanilla classes. The Fabric build rewrites {@code new Type(...)} calls in the
 * shared sources to these factories while copying them (see {@code patchedConstructorRewrites} in {@code fabric/build.gradle}).
 */
public final class PatchedConstructors {

    private PatchedConstructors() {
    }

    /**
     * Vanilla's {@code RegistryFriendlyByteBuf(ByteBuf, RegistryAccess)}.
     */
    public static RegistryFriendlyByteBuf registryFriendlyByteBuf(ByteBuf source, RegistryAccess registryAccess) {
        return new RegistryFriendlyByteBuf(source, registryAccess);
    }

    /**
     * NeoForge's {@code RegistryFriendlyByteBuf(ByteBuf, RegistryAccess, ConnectionType)}. The connection type only selects NeoForge specific
     * encodings on NeoForge; there are none on Fabric, so it is ignored.
     */
    public static RegistryFriendlyByteBuf registryFriendlyByteBuf(ByteBuf source, RegistryAccess registryAccess, ConnectionType connectionType) {
        return new RegistryFriendlyByteBuf(source, registryAccess);
    }
}
