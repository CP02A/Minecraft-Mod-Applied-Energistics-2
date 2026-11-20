package appeng.fabric.shim;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import appeng.shim.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/**
 * NeoForge's {@link IEntityWithComplexSpawn}: the server sends the entity's spawn data in a payload right after the entity's spawn packet (in the same
 * bundle, from {@code ServerEntityMixin}), and the client passes it to {@link IEntityWithComplexSpawn#readSpawnData} (NeoForge's
 * {@code AdvancedAddEntityPayload}).
 */
public final class AdvancedAddEntity {

    private AdvancedAddEntity() {
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().registerLarge(Payload.TYPE, Payload.STREAM_CODEC, 8 * 1024 * 1024);
    }

    /**
     * Writes the spawn data of an entity implementing {@link IEntityWithComplexSpawn}.
     */
    public static Payload create(Entity entity, IEntityWithComplexSpawn complexSpawn) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), entity.registryAccess());
        try {
            complexSpawn.writeSpawnData(buf);
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new Payload(entity.getId(), data);
        } finally {
            buf.release();
        }
    }

    public record Payload(int entityId, byte[] customPayload) implements CustomPacketPayload {

        public static final Type<Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("ae2_shim", "advanced_add_entity"));
        public static final StreamCodec<FriendlyByteBuf, Payload> STREAM_CODEC = StreamCodec.composite(
              ByteBufCodecs.VAR_INT, Payload::entityId,
              ByteBufCodecs.BYTE_ARRAY, Payload::customPayload,
              Payload::new
        );

        @Override
        public Type<Payload> type() {
            return TYPE;
        }
    }
}
