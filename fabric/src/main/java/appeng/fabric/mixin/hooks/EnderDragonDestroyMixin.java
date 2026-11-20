package appeng.fabric.mixin.hooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's {@code IBlockExtension#canEntityDestroy} for the ender dragon, like NeoForge's patch of {@code EnderDragon#checkWalls}: a block the dragon
 * may not destroy is treated like a {@code dragon_immune} block (the dragon hits it like a wall).
 */
@Mixin(EnderDragon.class)
public abstract class EnderDragonDestroyMixin {

    @WrapOperation(method = "checkWalls", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean ae2$canEntityDestroy(BlockState state, TagKey<Block> tag, Operation<Boolean> original, ServerLevel level, @Local BlockPos blockPos) {
        boolean result = original.call(state, tag);
        if (result || tag != BlockTags.DRAGON_IMMUNE) {
            return result;
        }
        return !state.canEntityDestroy(level, blockPos, (EnderDragon) (Object) this);
    }
}
