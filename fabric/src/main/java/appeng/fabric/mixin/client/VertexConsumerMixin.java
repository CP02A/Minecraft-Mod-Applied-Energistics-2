package appeng.fabric.mixin.client;

import appeng.shim.neoforged.neoforge.client.model.quad.BakedColors;
import appeng.shim.neoforged.neoforge.client.model.quad.BakedNormals;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Applies the per vertex colors and normals NeoForge adds to {@link BakedQuad} ({@code IBakedQuadExtension}) when Vanilla buffers quads, like
 * NeoForge's patches of {@code putBlockBakedQuad} (colors) and {@code putBakedQuad} (colors and normals). Used for items and the other
 * Vanilla paths that don't go through Fabric's renderer (for those see {@code ShimBlockStateModelPart}).
 */
@Mixin(VertexConsumer.class)
public interface VertexConsumerMixin {

    @WrapOperation(method = {"putBlockBakedQuad", "putBakedQuad"}, at = @At(value = "INVOKE",
          target = "Lcom/mojang/blaze3d/vertex/QuadInstance;getColor(I)I"))
    private int ae2$applyBakedColor(QuadInstance instance, int vertex, Operation<Integer> original, @Local(argsOnly = true) BakedQuad quad) {
        int color = original.call(instance, vertex);
        BakedColors colors = quad.bakedColors();
        return colors == BakedColors.DEFAULT ? color : ARGB.multiply(color, colors.color(vertex));
    }

    @WrapOperation(method = "putBakedQuad", at = @At(value = "INVOKE",
          target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;addVertex(FFFIFFIIFFF)V"))
    private void ae2$applyBakedNormal(VertexConsumer self, float x, float y, float z, int color, float u, float v, int overlayCoords, int lightCoords,
          float nx, float ny, float nz, Operation<Void> original, @Local(argsOnly = true) PoseStack.Pose pose, @Local(argsOnly = true) BakedQuad quad,
          @Local(ordinal = 1) int vertex) {
        BakedNormals normals = quad.bakedNormals();
        if (normals != BakedNormals.UNSPECIFIED) {
            int packed = normals.normal(vertex);
            if (!BakedNormals.isUnspecified(packed)) {
                Vector3f normal = BakedNormals.unpack(packed, new Vector3f()).mul(pose.normal());
                nx = normal.x();
                ny = normal.y();
                nz = normal.z();
            }
        }
        original.call(self, x, y, z, color, u, v, overlayCoords, lightCoords, nx, ny, nz);
    }
}
