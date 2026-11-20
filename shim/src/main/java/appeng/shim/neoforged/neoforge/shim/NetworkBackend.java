/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import appeng.shim.neoforged.neoforge.network.handling.IPayloadHandler;
import appeng.shim.neoforged.neoforge.network.registration.HandlerThread;
import org.jspecify.annotations.Nullable;

/**
 * Backend for the shimmed NeoForge networking API, implemented using the loader's networking API.
 */
public interface NetworkBackend {

    enum Direction {
        TO_CLIENT,
        TO_SERVER
    }

    /**
     * Registers a play payload. A {@code null} handler is only allowed for {@link Direction#TO_CLIENT}: the client handler is then registered later
     * with {@link #registerClientHandler} ({@code RegisterClientPayloadHandlersEvent}).
     */
    <T extends CustomPacketPayload> void registerPlay(Direction direction, CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
          @Nullable IPayloadHandler<T> handler, HandlerThread thread);

    /**
     * Registers a configuration payload, see {@link #registerPlay}.
     */
    <T extends CustomPacketPayload> void registerConfiguration(Direction direction, CustomPacketPayload.Type<T> type, StreamCodec<? super FriendlyByteBuf, T> codec,
          @Nullable IPayloadHandler<T> handler, HandlerThread thread);

    /**
     * Registers the client handler of a client-bound payload for all phases it was registered for ({@code RegisterClientPayloadHandlersEvent}).
     */
    <T extends CustomPacketPayload> void registerClientHandler(CustomPacketPayload.Type<T> type, HandlerThread thread, IPayloadHandler<T> handler);

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    void sendToAllPlayers(CustomPacketPayload payload);

    void sendToPlayersInDimension(ServerLevel level, CustomPacketPayload payload);

    void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload);

    void sendToPlayersNear(ServerLevel level, @Nullable ServerPlayer excluded, double x, double y, double z, double radius, CustomPacketPayload payload);

    void sendToPlayersTrackingEntity(Entity entity, CustomPacketPayload payload, boolean includeSelf);

    void sendToServer(CustomPacketPayload payload);
}
