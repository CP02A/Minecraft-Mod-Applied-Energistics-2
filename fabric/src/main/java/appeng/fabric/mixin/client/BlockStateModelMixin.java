package appeng.fabric.mixin.client;

import appeng.fabric.shim.client.LevelAwareBlockStateModel;
import appeng.shim.neoforged.neoforge.client.model.DynamicBlockStateModel;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Makes Fabric's renderer pass the level to NeoForge's level aware {@code collectParts} (model data), see {@link LevelAwareBlockStateModel}.
 * <p>
 * Applied to AE2's own {@link DynamicBlockStateModel} (every AE2 model that overrides the level aware {@code collectParts} implements it), not to
 * vanilla's {@code BlockStateModel}: another port adding its own {@code emitQuads} default to {@code BlockStateModel} (Mekanism's does) would give every
 * block state model two conflicting default {@code emitQuads} and rendering would fail with an {@code IncompatibleClassChangeError}.
 */
@Mixin(DynamicBlockStateModel.class)
public interface BlockStateModelMixin extends LevelAwareBlockStateModel {
}
