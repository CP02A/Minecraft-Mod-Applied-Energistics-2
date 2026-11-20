package appeng.fabric.mixin.hooks;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import appeng.fabric.shim.ServerHooks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import appeng.shim.neoforged.neoforge.common.NeoForge;
import appeng.shim.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's entity invulnerability check event, and entity tick events for passengers.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @ModifyReturnValue(method = "isInvulnerableToBase", at = @At("RETURN"))
    private boolean ae2$invulnerabilityCheck(boolean isVanillaInvulnerable, DamageSource source) {
        return NeoForge.EVENT_BUS.post(new EntityInvulnerabilityCheckEvent((Entity) (Object) this, source, isVanillaInvulnerable)).isInvulnerable();
    }

    @WrapOperation(method = "rideTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
    private void ae2$passengerTick(Entity entity, Operation<Void> original) {
        ServerHooks.tickWithEvents(entity, () -> original.call(entity));
    }
}
