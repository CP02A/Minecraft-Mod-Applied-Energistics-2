package appeng.fabric.mixin.client;

import appeng.fabric.shim.client.ShimBlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Makes Fabric's renderer apply NeoForge's ambient occlusion and per vertex color/normal data of model parts, see {@link ShimBlockStateModelPart}.
 */
@Mixin(BlockStateModelPart.class)
public interface BlockStateModelPartMixin extends ShimBlockStateModelPart {
}
