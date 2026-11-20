/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.client.model.quad;

import com.mojang.math.Transformation;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import appeng.shim.neoforged.neoforge.shim.extensions.IBakedQuadExtension;

/**
 * @implNote AE2 shim: NeoForge computes the normals of all quads baked from block model json, Vanilla does not. To transform the normals of
 *           those quads like on NeoForge, quads without normals get the normal computed from their transformed positions.
 */
public final class QuadTransforms {
    private QuadTransforms() {}

    /**
     * Returns a baked quad with the passed transformation applied.
     */
    public static BakedQuad applyTransformation(BakedQuad quad, Transformation transformation) {
        if (transformation.isIdentity()) {
            return quad;
        }
        IBakedQuadExtension ext = (IBakedQuadExtension) (Object) quad;
        var posTemp = new Vector4f();
        Vector3fc pos0 = transformPosition(posTemp, quad.position0(), transformation);
        Vector3fc pos1 = transformPosition(posTemp, quad.position1(), transformation);
        Vector3fc pos2 = transformPosition(posTemp, quad.position2(), transformation);
        Vector3fc pos3 = transformPosition(posTemp, quad.position3(), transformation);
        BakedNormals updatedNormals;
        if (ext.bakedNormals() == BakedNormals.UNSPECIFIED) {
            // AE2 shim: see the class javadoc
            updatedNormals = BakedNormals.of(BakedNormals.computeQuadNormal(pos0, pos1, pos2, pos3));
        } else {
            var normalTemp = new Vector3f();
            updatedNormals = switch (ext.bakedNormals()) {
                case BakedNormals.PerQuad(int n) -> BakedNormals.of(
                        transformNormal(normalTemp, n, transformation));
                case BakedNormals.PerVertex(int n0, int n1, int n2, int n3) -> BakedNormals.of(
                        transformNormal(normalTemp, n0, transformation),
                        transformNormal(normalTemp, n1, transformation),
                        transformNormal(normalTemp, n2, transformation),
                        transformNormal(normalTemp, n3, transformation));
            };
        }
        return IBakedQuadExtension.create(
                pos0,
                pos1,
                pos2,
                pos3,
                quad.packedUV0(),
                quad.packedUV1(),
                quad.packedUV2(),
                quad.packedUV3(),
                // TODO: the direction is currently not being transformed, but probably should be
                quad.direction(),
                quad.materialInfo(),
                updatedNormals,
                ext.bakedColors());
    }

    private static Vector3fc transformPosition(Vector4f temp, Vector3fc pos, Transformation transformation) {
        temp.set(pos.x(), pos.y(), pos.z(), 1);
        transformation.transformPosition(temp);
        temp.div(temp.w);
        return new Vector3f(temp.x(), temp.y(), temp.z());
    }

    private static int transformNormal(Vector3f temp, int packedNormal, Transformation transformation) {
        BakedNormals.unpack(packedNormal, temp);
        transformation.transformNormal(temp);
        return BakedNormals.pack(temp);
    }
}
