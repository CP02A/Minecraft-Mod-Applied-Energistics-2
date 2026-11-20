package appeng.fabric.mixin.hooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code IBlockExtension#isLadder}, like NeoForge's patch of {@link LivingEntity#onClimbable} (which replaces vanilla's climbable tag check with
 * {@code CommonHooks.isLivingOnLadder}). Vanilla's tag and trapdoor checks stay; a block that isn't tagged climbable can still be climbed when
 * {@code isLadder} says so (AE2's cable anchors). Unlike NeoForge, a block can't make a climbable tagged block unclimbable, and NeoForge's
 * {@code fullBoundingBoxLadders} option (off by default) isn't supported.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityClimbableMixin {

    @WrapOperation(method = "onClimbable", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean ae2$isLadder(BlockState state, TagKey<Block> tag, Operation<Boolean> original) {
        boolean result = original.call(state, tag);
        if (result || tag != BlockTags.CLIMBABLE) {
            return result;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        return state.isLadder(self.level(), self.blockPosition(), self);
    }
}
