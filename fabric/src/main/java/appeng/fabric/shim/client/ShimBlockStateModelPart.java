package appeng.fabric.shim.client;

import java.util.List;
import java.util.function.Predicate;
import appeng.shim.neoforged.neoforge.client.model.quad.BakedColors;
import appeng.shim.neoforged.neoforge.client.model.quad.BakedNormals;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.ShadeMode;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModelPart;
import net.fabricmc.fabric.api.client.renderer.v1.model.ModelHelper;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

/**
 * Added to {@link BlockStateModelPart} by {@code BlockStateModelPartMixin}: makes Fabric's renderer honour what NeoForge adds to block model
 * parts and quads: the part's {@code BlockStateModelPartExtension#ambientOcclusion()} tri-state, the per quad ambient occlusion flag of
 * {@code BakedQuad.MaterialInfo#ambientOcclusion()} and the per vertex colors and normals of {@code BakedQuad#bakedColors()}/{@code bakedNormals()}.
 * Otherwise identical to {@link FabricBlockStateModelPart}'s default implementation (Fabric's {@code VanillaBlockModelPartEncoder}).
 */
public interface ShimBlockStateModelPart extends FabricBlockStateModelPart {

    @Override
    default void emitQuads(QuadEmitter emitter, Predicate<@Nullable Direction> cullTest) {
        BlockStateModelPart part = (BlockStateModelPart) this;
        TriState partAo = switch (part.ambientOcclusion()) {
            case TRUE -> TriState.TRUE;
            case FALSE -> TriState.FALSE;
            case DEFAULT -> TriState.DEFAULT;
        };
        for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
            Direction cullFace = ModelHelper.faceFromIndex(i);
            if (cullTest.test(cullFace)) {
                continue;
            }
            List<BakedQuad> quads = part.getQuads(cullFace);
            for (int j = 0, size = quads.size(); j < size; j++) {
                BakedQuad quad = quads.get(j);
                emitter.cullFace(cullFace);
                emitter.fromBakedQuad(quad);
                emitter.ambientOcclusion(quad.materialInfo().ambientOcclusion() ? partAo : TriState.FALSE);
                emitter.shadeMode(ShadeMode.VANILLA);
                applyBakedData(emitter, quad);
                emitter.emit();
            }
        }
    }

    /**
     * Applies the per vertex colors and normals NeoForge adds to baked quads to a quad that was just copied from it with
     * {@link QuadEmitter#fromBakedQuad}.
     */
    static void applyBakedData(QuadEmitter emitter, BakedQuad quad) {
        BakedColors colors = quad.bakedColors();
        if (colors != BakedColors.DEFAULT) {
            for (int vertex = 0; vertex < 4; vertex++) {
                emitter.color(vertex, ARGB.multiply(emitter.color(vertex), colors.color(vertex)));
            }
        }
        BakedNormals normals = quad.bakedNormals();
        if (normals != BakedNormals.UNSPECIFIED) {
            for (int vertex = 0; vertex < 4; vertex++) {
                int normal = normals.normal(vertex);
                if (!BakedNormals.isUnspecified(normal)) {
                    emitter.normal(vertex, BakedNormals.unpackX(normal), BakedNormals.unpackY(normal), BakedNormals.unpackZ(normal));
                }
            }
        }
    }
}
