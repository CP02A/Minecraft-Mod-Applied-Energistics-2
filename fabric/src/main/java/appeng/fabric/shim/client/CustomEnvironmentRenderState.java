package appeng.fabric.shim.client;

import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.jspecify.annotations.Nullable;

import appeng.shim.neoforged.neoforge.client.CustomCloudsRenderer;
import appeng.shim.neoforged.neoforge.client.CustomSkyboxRenderer;
import appeng.shim.neoforged.neoforge.client.CustomWeatherEffectRenderer;

/**
 * The custom environment effect renderers NeoForge adds as fields to {@link LevelRenderState} ({@code customSkyboxRenderer},
 * {@code customCloudsRenderer}, {@code customWeatherEffectRenderer}). Implemented by {@code LevelRenderStateMixin}, set during the level
 * extraction and cleared by {@link LevelRenderState#reset()}.
 */
public interface CustomEnvironmentRenderState {

    static CustomEnvironmentRenderState of(LevelRenderState state) {
        return (CustomEnvironmentRenderState) state;
    }

    @Nullable
    CustomSkyboxRenderer ae2$getCustomSkyboxRenderer();

    @Nullable
    CustomCloudsRenderer ae2$getCustomCloudsRenderer();

    @Nullable
    CustomWeatherEffectRenderer ae2$getCustomWeatherEffectRenderer();

    void ae2$setCustomRenderers(@Nullable CustomSkyboxRenderer skybox, @Nullable CustomCloudsRenderer clouds,
          @Nullable CustomWeatherEffectRenderer weatherEffects);
}
