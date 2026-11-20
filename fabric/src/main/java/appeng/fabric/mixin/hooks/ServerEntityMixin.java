package appeng.fabric.mixin.hooks;

import java.util.function.Consumer;
import appeng.fabric.shim.AdvancedAddEntity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import appeng.shim.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NeoForge's {@link IEntityWithComplexSpawn}, like NeoForge's patch of {@link ServerEntity#sendPairingData} ({@code IEntityExtension#sendPairingData}): the
 * entity's spawn data is sent right after its spawn packet, so it arrives in the same bundle before any other data of the entity.
 */
@Mixin(ServerEntity.class)
public abstract class ServerEntityMixin {

    @Shadow
    @Final
    private Entity entity;

    @SuppressWarnings("unchecked")
    @Inject(method = "sendPairingData", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V", ordinal = 0, shift = At.Shift.AFTER))
    private void ae2$sendComplexSpawnData(ServerPlayer player, Consumer<Packet<ClientGamePacketListener>> broadcast, CallbackInfo ci) {
        if (entity instanceof IEntityWithComplexSpawn complexSpawn) {
            //The custom payload packet is a common packet, which game packet listeners handle as well
            Packet<?> packet = ServerPlayNetworking.createClientboundPacket(AdvancedAddEntity.create(entity, complexSpawn));
            broadcast.accept((Packet<ClientGamePacketListener>) packet);
        }
    }
}
