package appeng.fabric.mixin.hooks;

import java.util.Map;
import appeng.fabric.shim.BiomeModifierBridge;
import net.minecraft.core.HolderSet;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Returns the settings modified by NeoForge's structure modifiers (applied by {@link BiomeModifierBridge}), like NeoForge's redirects of the
 * {@code settings} field reads to {@code Structure#getModifiedStructureSettings}.
 */
@Mixin(Structure.class)
public abstract class StructureMixin implements BiomeModifierBridge.ModifiedStructureSettings {

    @Unique
    private Structure.@Nullable StructureSettings ae2$modifiedSettings;

    @Override
    public void ae2$setModifiedSettings(Structure.@Nullable StructureSettings settings) {
        this.ae2$modifiedSettings = settings;
    }

    @Inject(method = "biomes", at = @At("HEAD"), cancellable = true)
    private void ae2$modifiedBiomes(CallbackInfoReturnable<HolderSet<Biome>> cir) {
        if (ae2$modifiedSettings != null) {
            cir.setReturnValue(ae2$modifiedSettings.biomes());
        }
    }

    @Inject(method = "spawnOverrides", at = @At("HEAD"), cancellable = true)
    private void ae2$modifiedSpawnOverrides(CallbackInfoReturnable<Map<MobCategory, StructureSpawnOverride>> cir) {
        if (ae2$modifiedSettings != null) {
            cir.setReturnValue(ae2$modifiedSettings.spawnOverrides());
        }
    }

    @Inject(method = "step", at = @At("HEAD"), cancellable = true)
    private void ae2$modifiedStep(CallbackInfoReturnable<GenerationStep.Decoration> cir) {
        if (ae2$modifiedSettings != null) {
            cir.setReturnValue(ae2$modifiedSettings.step());
        }
    }

    @Inject(method = "terrainAdaptation", at = @At("HEAD"), cancellable = true)
    private void ae2$modifiedTerrainAdaptation(CallbackInfoReturnable<TerrainAdjustment> cir) {
        if (ae2$modifiedSettings != null) {
            cir.setReturnValue(ae2$modifiedSettings.terrainAdaptation());
        }
    }
}
