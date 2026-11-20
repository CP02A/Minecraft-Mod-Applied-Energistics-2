/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import appeng.shim.neoforged.neoforge.client.model.quad.BakedColors;
import appeng.shim.neoforged.neoforge.client.model.quad.BakedNormals;
import org.jspecify.annotations.Nullable;
import org.joml.Vector3fc;

/**
 * AE2 shim: The {@code bakedNormals} and {@code bakedColors} record components NeoForge adds to {@link BakedQuad}, injected as an interface.
 *
 * @apiNote The values are stored by the loader (a mixin on {@link BakedQuad}). Quads with normals or colors are created with
 *          {@link #create}, NeoForge's 12 argument constructor.
 */
public interface IBakedQuadExtension {

    /**
     * {@return the normals of the quad's vertices}
     */
    default BakedNormals bakedNormals() {
        return BakedNormals.UNSPECIFIED;
    }

    /**
     * {@return the colors of the quad's vertices, multiplied with the tint}
     */
    default BakedColors bakedColors() {
        return BakedColors.DEFAULT;
    }

    /**
     * AE2 shim: Sets the baked normals and colors. Only to be called right after the quad was constructed (by {@link #create}).
     */
    default void ae2$setBakedData(BakedNormals normals, BakedColors colors) {
        throw new UnsupportedOperationException("Baked quad data is not supported by this loader");
    }

    /**
     * AE2 shim: NeoForge's {@code BakedQuad(Vector3fc, Vector3fc, Vector3fc, Vector3fc, long, long, long, long, Direction, MaterialInfo, BakedNormals, BakedColors)}
     * constructor.
     */
    static BakedQuad create(Vector3fc position0, Vector3fc position1, Vector3fc position2, Vector3fc position3, long packedUV0, long packedUV1,
          long packedUV2, long packedUV3, net.minecraft.core.Direction direction, BakedQuad.MaterialInfo materialInfo, @Nullable BakedNormals bakedNormals,
          @Nullable BakedColors bakedColors) {
        BakedQuad quad = new BakedQuad(position0, position1, position2, position3, packedUV0, packedUV1, packedUV2, packedUV3, direction, materialInfo);
        if (bakedNormals == null) {
            bakedNormals = BakedNormals.UNSPECIFIED;
        }
        if (bakedColors == null) {
            bakedColors = BakedColors.DEFAULT;
        }
        if (bakedNormals != BakedNormals.UNSPECIFIED || !bakedColors.equals(BakedColors.DEFAULT)) {
            ((IBakedQuadExtension) (Object) quad).ae2$setBakedData(bakedNormals, bakedColors);
        }
        return quad;
    }
}
