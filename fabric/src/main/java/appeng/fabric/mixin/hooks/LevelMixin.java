package appeng.fabric.mixin.hooks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import appeng.fabric.shim.FreshBlockEntityTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Calls NeoForge's {@code BlockEntity#onLoad} for block entities that were added to the level, at the start of the next block entity tick.
 */
@Mixin(Level.class)
public abstract class LevelMixin implements FreshBlockEntityTracker {

    @Unique
    private final List<BlockEntity> ae2$freshBlockEntities = new ArrayList<>();
    @Unique
    private final List<BlockEntity> ae2$pendingFreshBlockEntities = new ArrayList<>();
    @Unique
    private boolean ae2$loadingBlockEntities;

    @Override
    public void ae2$addFreshBlockEntities(Collection<BlockEntity> blockEntities) {
        (ae2$loadingBlockEntities ? ae2$pendingFreshBlockEntities : ae2$freshBlockEntities).addAll(blockEntities);
    }

    @Inject(method = "tickBlockEntities", at = @At("HEAD"))
    private void ae2$loadFreshBlockEntities(CallbackInfo ci) {
        if (!ae2$pendingFreshBlockEntities.isEmpty()) {
            ae2$freshBlockEntities.addAll(ae2$pendingFreshBlockEntities);
            ae2$pendingFreshBlockEntities.clear();
        }
        if (!ae2$freshBlockEntities.isEmpty()) {
            ae2$loadingBlockEntities = true;
            try {
                for (BlockEntity blockEntity : ae2$freshBlockEntities) {
                    //Only call onLoad on block entities that have been fully added to the level
                    if (!blockEntity.isRemoved() && blockEntity.hasLevel()) {
                        blockEntity.onLoad();
                    }
                }
            } finally {
                ae2$loadingBlockEntities = false;
            }
            ae2$freshBlockEntities.clear();
        }
    }
}
