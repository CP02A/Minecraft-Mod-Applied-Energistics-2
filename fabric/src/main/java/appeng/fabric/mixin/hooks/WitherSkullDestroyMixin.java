package appeng.fabric.mixin.hooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code IBlockExtension#canEntityDestroy} for the explosions of dangerous (blue) wither skulls, like NeoForge's patch of
 * {@code WitherSkull#getBlockExplosionResistance}: only blocks the skull may destroy get their explosion resistance capped.
 */
@Mixin(WitherSkull.class)
public abstract class WitherSkullDestroyMixin {

    @WrapOperation(method = "getBlockExplosionResistance", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;canDestroy(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean ae2$canEntityDestroy(BlockState state, Operation<Boolean> original, Explosion explosion, BlockGetter level, BlockPos pos) {
        return original.call(state) && state.canEntityDestroy(level, pos, (WitherSkull) (Object) this);
    }
}
