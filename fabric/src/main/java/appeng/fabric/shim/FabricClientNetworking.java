package appeng.fabric.shim;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import appeng.fabric.shim.FabricNetworkBackend.Phase;
import appeng.shim.neoforged.fml.ModLoader;
import appeng.shim.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import appeng.shim.neoforged.neoforge.network.handling.IPayloadHandler;
import appeng.shim.neoforged.neoforge.network.registration.HandlerThread;

/**
 * Client side of {@link FabricNetworkBackend}, only loaded on the client.
 */
public final class FabricClientNetworking {

    /**
     * The phases each client-bound payload has a client handler for.
     */
    private static final Map<Identifier, Set<Phase>> HANDLED_PHASES = new ConcurrentHashMap<>();
    private static boolean clientHandlersRegistered;

    private FabricClientNetworking() {
    }

    /**
     * Fires NeoForge's {@link RegisterClientPayloadHandlersEvent} (NeoForge's {@code ClientNetworkRegistry#setup}). Must be called once on the client,
     * after {@code RegisterPayloadHandlersEvent}.
     *
     * @throws IllegalStateException if a client-bound payload has no client handler afterwards, like on NeoForge
     */
    public static void registerClientPayloadHandlers() {
        if (clientHandlersRegistered) {
            throw new IllegalStateException("The client payload handlers can only be registered once.");
        }
        ModLoader.postEvent(new RegisterClientPayloadHandlersEvent());
        clientHandlersRegistered = true;
        List<Identifier> missingHandlers = FabricNetworkBackend.CLIENTBOUND_PHASES.entrySet().stream()
              .filter(entry -> !HANDLED_PHASES.getOrDefault(entry.getKey(), Set.of()).containsAll(entry.getValue()))
              .map(Map.Entry::getKey)
              .sorted()
              .toList();
        if (!missingHandlers.isEmpty()) {
            throw new IllegalStateException("Some clientbound payloads are missing client-side handlers: " + missingHandlers);
        }
    }

    /**
     * Registers the client handler of a client-bound payload for every phase it was registered for (NeoForge's
     * {@code ClientNetworkRegistry#register}).
     */
    static <T extends CustomPacketPayload> void registerHandler(CustomPacketPayload.Type<T> type, HandlerThread thread, IPayloadHandler<T> handler) {
        if (clientHandlersRegistered) {
            throw new UnsupportedOperationException("Cannot register client-side handler for payload " + type.id() + " after registration phase.");
        }
        Set<Phase> phases = FabricNetworkBackend.CLIENTBOUND_PHASES.get(type.id());
        if (phases == null) {
            throw new IllegalArgumentException("Cannot register client handler for unknown or serverbound payload type " + type.id());
        }
        for (Phase phase : phases) {
            switch (phase) {
                case PLAY -> registerPlay(type, handler, thread);
                case CONFIGURATION -> registerConfiguration(type, handler, thread);
            }
        }
    }

    static <T extends CustomPacketPayload> void registerPlay(CustomPacketPayload.Type<T> type, IPayloadHandler<T> handler, HandlerThread thread) {
        markHandled(type, Phase.PLAY);
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> FabricNetworkBackend.handle(handler, payload,
              new FabricNetworkBackend.Context(context.player(), PacketFlow.CLIENTBOUND, context.responseSender(), context.client(), thread)));
    }

    static <T extends CustomPacketPayload> void registerConfiguration(CustomPacketPayload.Type<T> type, IPayloadHandler<T> handler, HandlerThread thread) {
        markHandled(type, Phase.CONFIGURATION);
        ClientConfigurationNetworking.registerGlobalReceiver(type, (payload, context) -> FabricNetworkBackend.handle(handler, payload,
              new FabricNetworkBackend.Context(null, PacketFlow.CLIENTBOUND, context.responseSender(), context.client(), thread)));
    }

    private static void markHandled(CustomPacketPayload.Type<?> type, Phase phase) {
        if (!HANDLED_PHASES.computeIfAbsent(type.id(), id -> EnumSet.noneOf(Phase.class)).add(phase)) {
            throw new IllegalStateException("Duplicate client handler for payload " + type.id() + " in phase " + phase);
        }
    }

    static void sendToServer(CustomPacketPayload payload) {
        ClientPlayNetworking.send(payload);
    }
}
