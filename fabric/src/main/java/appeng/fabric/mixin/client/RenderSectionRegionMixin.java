package appeng.fabric.mixin.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectFunction;
import appeng.fabric.shim.client.ModelDataSnapshotHolder;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import appeng.shim.neoforged.neoforge.model.data.ModelData;
import appeng.shim.neoforged.neoforge.model.data.ModelDataManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * NeoForge's model data snapshot of chunk meshing regions (set by {@link RenderRegionCacheMixin}).
 */
@Mixin(RenderSectionRegion.class)
public abstract class RenderSectionRegionMixin implements ModelDataSnapshotHolder {

    @Unique
    private Long2ObjectFunction<ModelData> ae2$modelDataSnapshot = ModelDataManager.EMPTY_SNAPSHOT;

    @Override
    public void ae2$setModelDataSnapshot(Long2ObjectFunction<ModelData> snapshot) {
        this.ae2$modelDataSnapshot = snapshot;
    }

    /**
     * Overrides {@code IBlockGetterExtension#getModelData(BlockPos)}.
     */
    public ModelData getModelData(BlockPos pos) {
        return ae2$modelDataSnapshot.get(pos.asLong());
    }
}
