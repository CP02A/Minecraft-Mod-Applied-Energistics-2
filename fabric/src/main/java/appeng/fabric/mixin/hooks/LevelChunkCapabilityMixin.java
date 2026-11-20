package appeng.fabric.mixin.hooks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Invalidates the capabilities at a position when the block there is replaced by another block.
 * <p>
 * NeoForge only invalidates automatically for block entity and chunk changes and leaves plain blocks to the mod that provides the capability.
 * Fabric mods don't know about NeoForge's capability caches: their storages are queried through Fabric's lookups (the loader fallback of the
 * capability bridge), whose providers are registered per block. Without this, a {@code BlockCapabilityCache} (storage bus, import/export bus,
 * P2P tunnel...) would keep the bridged storage of a plain block that has since been replaced.
 */
@Mixin(LevelChunk.class)
public abstract class LevelChunkCapabilityMixin {

    @Shadow
    @Final
    private Level level;

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void ae2$invalidateCapabilitiesOnBlockChange(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<@Nullable BlockState> cir) {
        BlockState oldState = cir.getReturnValue();
        if (oldState != null && level instanceof ServerLevel && !oldState.is(state.getBlock())) {
            level.invalidateCapabilities(pos);
        }
    }
}
