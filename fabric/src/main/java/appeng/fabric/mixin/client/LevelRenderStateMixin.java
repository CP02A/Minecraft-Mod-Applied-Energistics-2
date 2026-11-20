package appeng.fabric.mixin.client;

import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import appeng.fabric.shim.client.CustomEnvironmentRenderState;
import appeng.shim.neoforged.neoforge.client.CustomCloudsRenderer;
import appeng.shim.neoforged.neoforge.client.CustomSkyboxRenderer;
import appeng.shim.neoforged.neoforge.client.CustomWeatherEffectRenderer;

/**
 * NeoForge's additions to {@link LevelRenderState}: the custom environment effect renderers of the frame, and clearing the render data
 * of {@code BaseRenderState} (injected as {@code IBaseRenderStateExtension}) when the state is reset for a new frame.
 */
@Mixin(LevelRenderState.class)
public abstract class LevelRenderStateMixin implements CustomEnvironmentRenderState {

    @Unique
    @Nullable
    private CustomSkyboxRenderer ae2$customSkyboxRenderer;
    @Unique
    @Nullable
    private CustomCloudsRenderer ae2$customCloudsRenderer;
    @Unique
    @Nullable
    private CustomWeatherEffectRenderer ae2$customWeatherEffectRenderer;

    @Inject(method = "reset", at = @At("TAIL"))
    private void ae2$reset(CallbackInfo ci) {
        ae2$setCustomRenderers(null, null, null);
        ((LevelRenderState) (Object) this).resetRenderData();
    }

    @Override
    public @Nullable CustomSkyboxRenderer ae2$getCustomSkyboxRenderer() {
        return ae2$customSkyboxRenderer;
    }

    @Override
    public @Nullable CustomCloudsRenderer ae2$getCustomCloudsRenderer() {
        return ae2$customCloudsRenderer;
    }

    @Override
    public @Nullable CustomWeatherEffectRenderer ae2$getCustomWeatherEffectRenderer() {
        return ae2$customWeatherEffectRenderer;
    }

    @Override
    public void ae2$setCustomRenderers(@Nullable CustomSkyboxRenderer skybox, @Nullable CustomCloudsRenderer clouds,
          @Nullable CustomWeatherEffectRenderer weatherEffects) {
        this.ae2$customSkyboxRenderer = skybox;
        this.ae2$customCloudsRenderer = clouds;
        this.ae2$customWeatherEffectRenderer = weatherEffects;
    }
}
