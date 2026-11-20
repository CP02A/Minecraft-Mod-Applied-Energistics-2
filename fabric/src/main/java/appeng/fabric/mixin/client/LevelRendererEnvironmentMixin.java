package appeng.fabric.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import appeng.fabric.shim.client.CustomEnvironmentRenderState;
import appeng.shim.neoforged.neoforge.client.CustomCloudsRenderer;
import appeng.shim.neoforged.neoforge.client.CustomSkyboxRenderer;
import appeng.shim.neoforged.neoforge.client.CustomWeatherEffectRenderer;

/**
 * NeoForge's patches of {@link LevelRenderer} that let the custom environment effect renderers of the frame (see
 * {@link CustomEnvironmentRenderState}) prepare their geometry and replace the vanilla sky, cloud and rain/snow rendering, in both the
 * classic and the order independent transparency (OIT) paths.
 * <p>
 * Difference to NeoForge: {@link CustomCloudsRenderer#renderCloudsOit} receives the cloud pass parameters vanilla passes to
 * {@link CloudRenderer#renderOit}, NeoForge passes the main OIT parameters.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererEnvironmentMixin {

    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @WrapOperation(method = "lambda$addSkyPass$0", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/renderer/SkyRenderer;render(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V"))
    private void ae2$renderCustomSky(SkyRenderer skyRenderer, GpuBufferSlice skyFog, SkyRenderState state, Operation<Void> original) {
        CustomSkyboxRenderer custom = CustomEnvironmentRenderState.of(levelRenderState).ae2$getCustomSkyboxRenderer();
        if (custom == null || !custom.renderSky(levelRenderState, state, levelRenderState.cameraRenderState.viewRotationMatrix, skyFog)) {
            original.call(skyRenderer, skyFog, state);
        }
    }

    @WrapOperation(method = "prepareTranslucents", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/renderer/CloudRenderer;prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V"))
    private void ae2$prepareCustomClouds(CloudRenderer cloudRenderer, int color, CloudStatus status, float height, int range, Vec3 cameraPos,
          long gameTime, float partialTicks, Operation<Void> original) {
        CustomCloudsRenderer custom = CustomEnvironmentRenderState.of(levelRenderState).ae2$getCustomCloudsRenderer();
        if (custom != null) {
            custom.prepare(levelRenderState, cameraPos, status, color, height, range, levelRenderState.cameraRenderState.viewRotationMatrix);
        }
        original.call(cloudRenderer, color, status, height, range, cameraPos, gameTime, partialTicks);
    }

    @WrapOperation(method = "prepareTranslucents", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;prepare(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/state/level/WeatherRenderState;)V"))
    private void ae2$prepareCustomWeather(WeatherEffectRenderer weatherRenderer, Vec3 cameraPos, WeatherRenderState state, Operation<Void> original) {
        original.call(weatherRenderer, cameraPos, state);
        CustomWeatherEffectRenderer custom = CustomEnvironmentRenderState.of(levelRenderState).ae2$getCustomWeatherEffectRenderer();
        if (custom != null) {
            custom.prepare(levelRenderState, state, cameraPos);
        }
    }

    @WrapOperation(method = "executeOit", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;renderOit(Lnet/minecraft/client/renderer/oit/OitStage;Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void ae2$renderCustomWeatherOit(WeatherEffectRenderer weatherRenderer, OitStage stage, WeatherRenderState state, RenderPass renderPass,
          Operation<Void> original) {
        CustomWeatherEffectRenderer custom = CustomEnvironmentRenderState.of(levelRenderState).ae2$getCustomWeatherEffectRenderer();
        if (custom == null || !custom.renderSnowAndRainOit(levelRenderState, state, levelRenderState.cameraRenderState.pos, stage, renderPass)) {
            original.call(weatherRenderer, stage, state, renderPass);
        }
    }

    @WrapOperation(method = "executeOit", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/renderer/CloudRenderer;renderOit(Lnet/minecraft/client/CloudStatus;Lnet/minecraft/client/renderer/oit/OitStage;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lnet/minecraft/client/renderer/oit/OitRenderPassProvider$Parameters;)V"))
    private void ae2$renderCustomCloudsOit(CloudRenderer cloudRenderer, CloudStatus status, OitStage stage, GpuTextureView mainDepthTextureView,
          OitRenderPassProvider.Parameters params, Operation<Void> original) {
        CustomCloudsRenderer custom = CustomEnvironmentRenderState.of(levelRenderState).ae2$getCustomCloudsRenderer();
        if (custom == null || !custom.renderCloudsOit(levelRenderState, status, levelRenderState.cameraRenderState.viewRotationMatrix, stage,
              mainDepthTextureView, params)) {
            original.call(cloudRenderer, status, stage, mainDepthTextureView, params);
        }
    }

    @WrapOperation(method = "executeClassicTransparency", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/renderer/CloudRenderer;render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void ae2$renderCustomClouds(CloudRenderer cloudRenderer, CloudStatus status, RenderPass renderPass, Operation<Void> original) {
        CustomCloudsRenderer custom = CustomEnvironmentRenderState.of(levelRenderState).ae2$getCustomCloudsRenderer();
        if (custom == null || !custom.renderClouds(levelRenderState, status, levelRenderState.cameraRenderState.viewRotationMatrix, renderPass)) {
            original.call(cloudRenderer, status, renderPass);
        }
    }

    @WrapOperation(method = "executeClassicTransparency", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void ae2$renderCustomWeather(WeatherEffectRenderer weatherRenderer, WeatherRenderState state, RenderPass renderPass,
          Operation<Void> original) {
        CustomWeatherEffectRenderer custom = CustomEnvironmentRenderState.of(levelRenderState).ae2$getCustomWeatherEffectRenderer();
        if (custom == null || !custom.renderSnowAndRain(levelRenderState, state, levelRenderState.cameraRenderState.pos, renderPass)) {
            original.call(weatherRenderer, state, renderPass);
        }
    }
}
