package appeng.fabric.mixin.client;

import appeng.shim.neoforged.neoforge.shim.extensions.IBakedQuadMaterialInfoExtension;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Stores the ambient occlusion flag NeoForge adds to {@link BakedQuad.MaterialInfo} as a record component
 * ({@link IBakedQuadMaterialInfoExtension}). Applied by {@code ShimBlockStateModelPart}.
 */
@Mixin(BakedQuad.MaterialInfo.class)
public abstract class BakedQuadMaterialInfoMixin implements IBakedQuadMaterialInfoExtension {

    @Unique
    private boolean ae2$noAmbientOcclusion;

    @Override
    public boolean ambientOcclusion() {
        return !ae2$noAmbientOcclusion;
    }

    @Override
    public void ae2$disableAmbientOcclusion() {
        ae2$noAmbientOcclusion = true;
    }
}
