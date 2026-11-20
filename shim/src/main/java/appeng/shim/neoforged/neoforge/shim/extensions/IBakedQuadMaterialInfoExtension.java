/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: The {@code ambientOcclusion} record component NeoForge adds to {@link BakedQuad.MaterialInfo}, injected as an interface.
 *
 * @apiNote The flag is stored by the loader (a mixin on {@link BakedQuad.MaterialInfo}); it is not part of the record's
 *          {@code equals}/{@code hashCode}, so material infos with ambient occlusion disabled must not be interned. They are created
 *          with {@link #create}, NeoForge's 9 argument constructor.
 */
public interface IBakedQuadMaterialInfoExtension {

    /**
     * {@return {@code false} to force-disable AO for this quad or {@code true} to use the behavior dictated by
     * {@code BlockStateModelPartExtension#ambientOcclusion}}
     */
    default boolean ambientOcclusion() {
        return true;
    }

    /**
     * AE2 shim: Disables ambient occlusion. Only to be called right after the material info was constructed (by {@link #create}).
     */
    default void ae2$disableAmbientOcclusion() {
        throw new UnsupportedOperationException("Per quad ambient occlusion is not supported by this loader");
    }

    /**
     * AE2 shim: NeoForge's {@code MaterialInfo(TextureAtlasSprite, ChunkSectionLayer, RenderType, RenderType, RenderType, int, Direction, int, boolean)}
     * constructor.
     */
    static BakedQuad.MaterialInfo create(TextureAtlasSprite sprite, ChunkSectionLayer layer, RenderType itemRenderType, RenderType itemGlintRenderType,
          RenderType itemGlintSpecialRenderType, int tintIndex, @Nullable Direction shadeDirectionOverride, int lightEmission, boolean ambientOcclusion) {
        BakedQuad.MaterialInfo info = new BakedQuad.MaterialInfo(sprite, layer, itemRenderType, itemGlintRenderType, itemGlintSpecialRenderType, tintIndex,
              shadeDirectionOverride, lightEmission);
        if (!ambientOcclusion) {
            ((IBakedQuadMaterialInfoExtension) (Object) info).ae2$disableAmbientOcclusion();
        }
        return info;
    }
}
