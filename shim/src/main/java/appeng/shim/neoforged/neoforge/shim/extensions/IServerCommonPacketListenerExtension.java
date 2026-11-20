/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;

/**
 * AE2 shim: The payload sending method of NeoForge's {@code IServerCommonPacketListenerExtension}, injected as an interface into
 * {@link ServerCommonPacketListenerImpl} (NeoForge injects it into {@code ServerCommonPacketListener}).
 */
public interface IServerCommonPacketListenerExtension {

    /**
     * Sends a payload to the client of this listener.
     */
    default void send(CustomPacketPayload payload) {
        //Fabric API's networking encodes (and splits) custom payloads registered with its PayloadTypeRegistry when the packet is written
        ((ServerCommonPacketListenerImpl) this).send(new ClientboundCustomPayloadPacket(payload));
    }
}
