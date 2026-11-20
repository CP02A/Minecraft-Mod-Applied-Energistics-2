/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.network.registration;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import appeng.shim.neoforged.neoforge.network.handling.IPayloadHandler;
import appeng.shim.neoforged.neoforge.shim.NetworkBackend.Direction;
import appeng.shim.neoforged.neoforge.shim.ShimServices;
import org.jspecify.annotations.Nullable;

/**
 * Builder-style helper for registering {@link CustomPacketPayload}s, used for modded networking.
 *
 * <p>AE2 shim: Registers payloads with the loader's networking API. Like on NeoForge, client-bound payloads registered without a client
 * handler must get one from {@code RegisterClientPayloadHandlersEvent}.
 *
 * @apiNote Payload versions are not negotiated; both sides are required to have the same version of the mod.
 */
public class PayloadRegistrar {

    private String version;
    private boolean optional = false;
    private HandlerThread thread = HandlerThread.MAIN;

    public PayloadRegistrar(String version) {
        this.version = version;
    }

    private PayloadRegistrar(PayloadRegistrar source) {
        this.version = source.version;
        this.optional = source.optional;
        this.thread = source.thread;
    }

    /**
     * Registers a client-bound payload for the play phase.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar playToClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
          IPayloadHandler<T> handler) {
        ShimServices.NETWORK.registerPlay(Direction.TO_CLIENT, type, codec, handler, thread);
        return this;
    }

    /**
     * Registers a client-bound payload for the play phase without a handler. The missing handler must be registered via {@code RegisterClientPayloadHandlersEvent}.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar playToClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        ShimServices.NETWORK.registerPlay(Direction.TO_CLIENT, type, codec, null, thread);
        return this;
    }

    /**
     * Registers a server-bound payload for the play phase.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar playToServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
          IPayloadHandler<T> handler) {
        ShimServices.NETWORK.registerPlay(Direction.TO_SERVER, type, codec, handler, thread);
        return this;
    }

    /**
     * Registers a bidirectional payload for the play phase.
     * <p>
     * If the provided {@linkplain IPayloadHandler client handler} is null, it must be registered via {@code RegisterClientPayloadHandlersEvent}
     */
    public <T extends CustomPacketPayload> PayloadRegistrar playBidirectional(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
          IPayloadHandler<T> serverHandler, @Nullable IPayloadHandler<T> clientHandler) {
        ShimServices.NETWORK.registerPlay(Direction.TO_CLIENT, type, codec, clientHandler, thread);
        ShimServices.NETWORK.registerPlay(Direction.TO_SERVER, type, codec, serverHandler, thread);
        return this;
    }

    /**
     * Registers a bidirectional payload for the play phase.
     * <p>
     * The provided handler is registered for serverbound payloads and the client-side handler must be registered via {@code RegisterClientPayloadHandlersEvent}
     */
    public <T extends CustomPacketPayload> PayloadRegistrar playBidirectional(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
          IPayloadHandler<T> serverHandler) {
        return this.playBidirectional(type, codec, serverHandler, null);
    }

    /**
     * Registers a client-bound payload for the configuration phase.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar configurationToClient(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          IPayloadHandler<T> handler) {
        ShimServices.NETWORK.registerConfiguration(Direction.TO_CLIENT, type, codec, handler, thread);
        return this;
    }

    /**
     * Registers a client-bound payload for the configuration phase without a handler. The missing handler must be registered via {@code RegisterClientPayloadHandlersEvent}.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar configurationToClient(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec) {
        ShimServices.NETWORK.registerConfiguration(Direction.TO_CLIENT, type, codec, null, thread);
        return this;
    }

    /**
     * Registers a server-bound payload for the configuration phase.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar configurationToServer(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          IPayloadHandler<T> handler) {
        ShimServices.NETWORK.registerConfiguration(Direction.TO_SERVER, type, codec, handler, thread);
        return this;
    }

    /**
     * Registers a bidirectional payload for the configuration phase.
     * <p>
     * If the provided {@linkplain IPayloadHandler client handler} is null, it must be registered via {@code RegisterClientPayloadHandlersEvent}
     */
    public <T extends CustomPacketPayload> PayloadRegistrar configurationBidirectional(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          IPayloadHandler<T> serverHandler, @Nullable IPayloadHandler<T> clientHandler) {
        ShimServices.NETWORK.registerConfiguration(Direction.TO_CLIENT, type, codec, clientHandler, thread);
        ShimServices.NETWORK.registerConfiguration(Direction.TO_SERVER, type, codec, serverHandler, thread);
        return this;
    }

    /**
     * Registers a bidirectional payload for the configuration phase.
     * <p>
     * The provided handler is registered for serverbound payloads and the client-side handler must be registered via {@code RegisterClientPayloadHandlersEvent}
     */
    public <T extends CustomPacketPayload> PayloadRegistrar configurationBidirectional(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          IPayloadHandler<T> serverHandler) {
        return this.configurationBidirectional(type, codec, serverHandler, null);
    }

    /**
     * Registers a client-bound payload for all phases.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar commonToClient(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          IPayloadHandler<T> handler) {
        ShimServices.NETWORK.registerPlay(Direction.TO_CLIENT, type, codec, handler, thread);
        ShimServices.NETWORK.registerConfiguration(Direction.TO_CLIENT, type, codec, handler, thread);
        return this;
    }

    /**
     * Registers a client-bound payload for all phases without a handler. The missing handler must be registered via {@code RegisterClientPayloadHandlersEvent}.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar commonToClient(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec) {
        ShimServices.NETWORK.registerPlay(Direction.TO_CLIENT, type, codec, null, thread);
        ShimServices.NETWORK.registerConfiguration(Direction.TO_CLIENT, type, codec, null, thread);
        return this;
    }

    /**
     * Registers a server-bound payload for all phases.
     */
    public <T extends CustomPacketPayload> PayloadRegistrar commonToServer(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          IPayloadHandler<T> handler) {
        ShimServices.NETWORK.registerPlay(Direction.TO_SERVER, type, codec, handler, thread);
        ShimServices.NETWORK.registerConfiguration(Direction.TO_SERVER, type, codec, handler, thread);
        return this;
    }

    /**
     * Registers a bidirectional payload for all phases.
     * <p>
     * If the provided {@linkplain IPayloadHandler client handler} is null, it must be registered via {@code RegisterClientPayloadHandlersEvent}
     */
    public <T extends CustomPacketPayload> PayloadRegistrar commonBidirectional(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          IPayloadHandler<T> serverHandler, @Nullable IPayloadHandler<T> clientHandler) {
        ShimServices.NETWORK.registerPlay(Direction.TO_CLIENT, type, codec, clientHandler, thread);
        ShimServices.NETWORK.registerConfiguration(Direction.TO_CLIENT, type, codec, clientHandler, thread);
        return commonToServer(type, codec, serverHandler);
    }

    /**
     * Registers a bidirectional payload for all phases.
     * <p>
     * The provided handler is registered for serverbound payloads and the client-side handler must be registered via {@code RegisterClientPayloadHandlersEvent}
     */
    public <T extends CustomPacketPayload> PayloadRegistrar commonBidirectional(CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          IPayloadHandler<T> serverHandler) {
        return this.commonBidirectional(type, codec, serverHandler, null);
    }

    /**
     * Creates a copy of this registrar with a different default handling thread.
     * <p>
     * The initial handling thread is {@link HandlerThread#MAIN}.
     *
     * @param thread The default handling thread.
     * @return A new registrar, which will map payload handlers to the desired thread.
     */
    public PayloadRegistrar executesOn(HandlerThread thread) {
        PayloadRegistrar clone = new PayloadRegistrar(this);
        clone.thread = thread;
        return clone;
    }

    /**
     * Creates a copy of this registrar with a different version.
     *
     * <p>AE2 shim: Versions are not negotiated on Fabric.
     *
     * @param version The version to use.
     * @return A new registrar, ready to configure payloads with that version.
     */
    public PayloadRegistrar versioned(String version) {
        PayloadRegistrar clone = new PayloadRegistrar(this);
        clone.version = version;
        return clone;
    }

    /**
     * Creates a copy of this registrar with optional mode enabled.
     *
     * <p>AE2 shim: Channels are not negotiated on Fabric, so every payload behaves as optional.
     *
     * @return A new registrar, ready to configure payloads as optional.
     */
    public PayloadRegistrar optional() {
        PayloadRegistrar clone = new PayloadRegistrar(this);
        clone.optional = true;
        return clone;
    }
}
