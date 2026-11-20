package appeng.fabric.mixin.hooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code IBlockExtension#canEntityDestroy} for the wither breaking the blocks around it, like NeoForge's patch of
 * {@code WitherBoss#customServerAiStep} (NeoForge replaces vanilla's {@link WitherBoss#canDestroy} check, whose result is also
 * {@code canEntityDestroy}'s default).
 */
@Mixin(WitherBoss.class)
public abstract class WitherBossDestroyMixin {

    @WrapOperation(method = "customServerAiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;canDestroy(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean ae2$canEntityDestroy(BlockState state, Operation<Boolean> original, ServerLevel level, @Local BlockPos blockPos) {
        return original.call(state) && state.canEntityDestroy(level, blockPos, (WitherBoss) (Object) this);
    }
}
