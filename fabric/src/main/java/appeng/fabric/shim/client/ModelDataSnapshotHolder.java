package appeng.fabric.shim.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectFunction;
import appeng.shim.neoforged.neoforge.model.data.ModelData;

/**
 * Added to {@code RenderSectionRegion}: holds the region's model data snapshot, taken on the main thread.
 */
public interface ModelDataSnapshotHolder {

    void ae2$setModelDataSnapshot(Long2ObjectFunction<ModelData> snapshot);
}
