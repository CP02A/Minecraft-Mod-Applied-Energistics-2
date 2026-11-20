package appeng.fabric.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import appeng.shim.neoforged.neoforge.client.CustomEnvironmentEffectsRendererManager;
import appeng.shim.neoforged.neoforge.client.CustomWeatherEffectRenderer;
import appeng.shim.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;

/**
 * NeoForge's patches of {@link ClientLevel}: the client block extensions' custom hit and destroy particles
 * ({@link IClientBlockExtensions#addHitEffects}, {@link IClientBlockExtensions#addDestroyEffects}) and the custom weather effect
 * renderer's rain ticking ({@link CustomWeatherEffectRenderer#tickRain}).
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelEffectsMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
    private void ae2$addDestroyEffects(BlockPos pos, BlockState blockState, CallbackInfo ci) {
        if (!blockState.isAir() && IClientBlockExtensions.of(blockState).addDestroyEffects(blockState, (ClientLevel) (Object) this, pos,
              minecraft.particleEngine)) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "addBreakingBlockEffects", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/multiplayer/ClientLevel;addBreakingParticles(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void ae2$addHitEffects(ClientLevel level, BlockPos pos, Direction direction, BlockState blockState, Operation<Void> original) {
        if (!IClientBlockExtensions.of(blockState).addHitEffects(blockState, level, pos, direction, minecraft.particleEngine)) {
            original.call(level, pos, direction, blockState);
        }
    }

    @Inject(method = "tickWeatherEffects", at = @At("HEAD"), cancellable = true)
    private void ae2$tickCustomRain(CallbackInfo ci) {
        ClientLevel level = (ClientLevel) (Object) this;
        var camera = minecraft.gameRenderer.mainCamera();
        CustomWeatherEffectRenderer renderer = CustomEnvironmentEffectsRendererManager.getCustomWeatherEffectRenderer(level, camera.position());
        if (renderer != null && renderer.tickRain(level, level.getGameTime(), camera)) {
            ci.cancel();
        }
    }
}
