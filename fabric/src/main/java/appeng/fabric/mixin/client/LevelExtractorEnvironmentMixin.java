package appeng.fabric.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import appeng.fabric.shim.client.CustomEnvironmentRenderState;
import appeng.shim.neoforged.neoforge.client.CustomEnvironmentEffectsRendererManager;
import appeng.shim.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import appeng.shim.neoforged.neoforge.common.NeoForge;

/**
 * The end of NeoForge's patch of {@link LevelExtractor#extract}: looks up the custom environment effect renderers for the camera position
 * (from the {@code ae2_shim:custom_*} environment attributes) and fires {@link ExtractLevelRenderStateEvent}.
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorEnvironmentMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private ClientLevel level;

    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @Inject(method = "extract", at = @At("TAIL"))
    private void ae2$extractCustomState(DeltaTracker deltaTracker, Camera camera, float worldPartialTicks, CallbackInfo ci) {
        Vec3 position = camera.position();
        CustomEnvironmentRenderState.of(levelRenderState).ae2$setCustomRenderers(
              CustomEnvironmentEffectsRendererManager.getCustomSkyboxRenderer(level, position),
              CustomEnvironmentEffectsRendererManager.getCustomCloudsRenderer(level, position),
              CustomEnvironmentEffectsRendererManager.getCustomWeatherEffectRenderer(level, position));
        NeoForge.EVENT_BUS.post(new ExtractLevelRenderStateEvent((LevelExtractor) (Object) this, levelRenderState,
              minecraft.gameRenderer.gameRenderState().optionsRenderState, level, camera, camera.getCullFrustum(), deltaTracker));
    }
}
