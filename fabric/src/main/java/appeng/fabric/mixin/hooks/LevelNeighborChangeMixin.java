package appeng.fabric.mixin.hooks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NeoForge's {@code IBlockExtension#onNeighborChange} ("a block entity next to this block changed, was created or was removed"), like NeoForge's patches
 * of {@link Level}: {@link Level#updateNeighbourForOutputSignal} (called by {@code BlockEntity#setChanged}, among others) notifies all six neighbors, and
 * {@link Level#removeBlockEntity} notifies them as well. Vanilla's comparator updates are left as they are.
 */
@Mixin(Level.class)
public abstract class LevelNeighborChangeMixin {

    @Unique
    private static final Direction[] AE2$DIRECTIONS = Direction.values();

    @Inject(method = "updateNeighbourForOutputSignal", at = @At("HEAD"))
    private void ae2$onNeighborChange(BlockPos pos, Block changedBlock, CallbackInfo ci) {
        ae2$notifyNeighborChange(pos);
    }

    @Inject(method = "removeBlockEntity", at = @At("TAIL"))
    private void ae2$onBlockEntityRemoved(BlockPos pos, CallbackInfo ci) {
        ae2$notifyNeighborChange(pos);
    }

    @Unique
    private void ae2$notifyNeighborChange(BlockPos pos) {
        Level level = (Level) (Object) this;
        for (Direction direction : AE2$DIRECTIONS) {
            BlockPos neighborPos = pos.relative(direction);
            if (level.hasChunkAt(neighborPos)) {
                level.getBlockState(neighborPos).onNeighborChange(level, neighborPos, pos);
            }
        }
    }
}
