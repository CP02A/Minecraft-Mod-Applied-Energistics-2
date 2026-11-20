package appeng.fabric.mixin.hooks;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code IBlockExtension#getPistonPushReaction(BlockState)}, like NeoForge's patch of {@link BlockBehaviour.BlockStateBase#getPistonPushReaction}:
 * a non-null reaction returned by the block replaces the one of the block properties.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStatePushReactionMixin {

    @Shadow
    public abstract Block getBlock();

    @Shadow
    protected abstract BlockState asState();

    @ModifyReturnValue(method = "getPistonPushReaction", at = @At("RETURN"))
    private PushReaction ae2$getPistonPushReaction(PushReaction original) {
        PushReaction reaction = getBlock().getPistonPushReaction(asState());
        return reaction != null ? reaction : original;
    }
}
