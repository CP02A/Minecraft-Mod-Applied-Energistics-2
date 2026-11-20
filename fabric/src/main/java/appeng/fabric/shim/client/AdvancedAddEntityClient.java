package appeng.fabric.shim.client;

import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import appeng.fabric.shim.AdvancedAddEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import appeng.shim.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.slf4j.Logger;

/**
 * Client side of {@link AdvancedAddEntity}: passes the spawn data to the entity the server just spawned, like NeoForge's
 * {@code ClientPayloadHandler#handle(AdvancedAddEntityPayload)}.
 */
public final class AdvancedAddEntityClient {

    private static final Logger LOGGER = LogUtils.getLogger();

    private AdvancedAddEntityClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(AdvancedAddEntity.Payload.TYPE, (payload, context) -> {
            try {
                Entity entity = context.player().level().getEntity(payload.entityId());
                if (entity instanceof IEntityWithComplexSpawn complexSpawn) {
                    RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(payload.customPayload()), entity.registryAccess());
                    try {
                        complexSpawn.readSpawnData(buf);
                    } finally {
                        buf.release();
                    }
                }
            } catch (Throwable t) {
                LOGGER.error("Failed to handle advanced add entity from server.", t);
                context.client().getConnection().getConnection().disconnect(Component.translatable("neoforge.network.advanced_add_entity.failed", t.toString()));
            }
        });
    }
}
