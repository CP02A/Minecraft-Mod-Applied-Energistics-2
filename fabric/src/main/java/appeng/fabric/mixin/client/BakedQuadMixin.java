package appeng.fabric.mixin.client;

import appeng.shim.neoforged.neoforge.client.model.quad.BakedColors;
import appeng.shim.neoforged.neoforge.client.model.quad.BakedNormals;
import appeng.shim.neoforged.neoforge.shim.extensions.IBakedQuadExtension;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Stores the per vertex normals and colors NeoForge adds to {@link BakedQuad} as record components ({@link IBakedQuadExtension}). They are
 * applied by {@code ShimBlockStateModelPart} (Fabric renderer) and {@code VertexConsumerMixin} (Vanilla's quad buffering).
 */
@Mixin(BakedQuad.class)
public abstract class BakedQuadMixin implements IBakedQuadExtension {

    @Unique
    private @Nullable BakedNormals ae2$bakedNormals;
    @Unique
    private @Nullable BakedColors ae2$bakedColors;

    @Override
    public BakedNormals bakedNormals() {
        BakedNormals normals = ae2$bakedNormals;
        return normals == null ? BakedNormals.UNSPECIFIED : normals;
    }

    @Override
    public BakedColors bakedColors() {
        BakedColors colors = ae2$bakedColors;
        return colors == null ? BakedColors.DEFAULT : colors;
    }

    @Override
    public void ae2$setBakedData(BakedNormals normals, BakedColors colors) {
        ae2$bakedNormals = normals;
        ae2$bakedColors = colors;
    }
}
