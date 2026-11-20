/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.shim.extensions;

import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import java.util.List;
import java.util.Optional;

/**
 * AE2 shim: The methods NeoForge patches into {@link RenderPipeline}, injected as an interface.
 */
public interface IRenderPipelineExtension {

    /**
     * Create a {@link RenderPipeline.Builder} from this {@link RenderPipeline} to adjust its configuration and build a new, modified
     * {@link RenderPipeline} from it.
     *
     * @implNote AE2 shim: NeoForge copies the pipeline into the builder's private fields; this copies it through an equivalent
     *           {@link RenderPipeline.Snippet} instead.
     */
    default RenderPipeline.Builder toBuilder() {
        RenderPipeline self = (RenderPipeline) this;
        List<ColorTargetState> colorTargetStates = self.getColorTargetStates();
        ColorTargetState[] colorTargets = new ColorTargetState[8];
        int activeColorTargetStateCount = 0;
        for (int i = 0; i < colorTargets.length && i < colorTargetStates.size(); i++) {
            colorTargets[i] = colorTargetStates.get(i);
            if (colorTargets[i] != null) {
                activeColorTargetStateCount = i + 1;
            }
        }
        List<VertexFormat> vertexFormatBindings = self.getVertexFormatBindings();
        VertexFormat[] vertexFormats = new VertexFormat[16];
        for (int i = 0; i < vertexFormats.length && i < vertexFormatBindings.size(); i++) {
            vertexFormats[i] = vertexFormatBindings.get(i);
        }
        RenderPipeline.Snippet snippet = new RenderPipeline.Snippet(
              self.getShaders(),
              self.getShaderDefines().isEmpty() ? Optional.empty() : Optional.of(self.getShaderDefines()),
              self.getBindGroupLayouts().isEmpty() ? Optional.empty() : Optional.of(List.copyOf(self.getBindGroupLayouts())),
              colorTargets,
              activeColorTargetStateCount,
              Optional.ofNullable(self.getDepthStencilState()),
              Optional.of(self.getPolygonMode()),
              Optional.of(self.isCull()),
              vertexFormats,
              Optional.of(self.getPrimitiveTopology()),
              self.pushConstantSize()
        );
        return RenderPipeline.builder(snippet).withLocation(self.getLocation());
    }
}
