package appeng.fabric.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.shim.neoforged.neoforge.common.NeoForge;
import appeng.shim.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The client side {@link PlayerInteractEvent.LeftClickBlock} of NeoForge's patch of {@link MultiPlayerGameMode}:
 * <ul>
 * <li>{@code START} when starting to destroy a block: cancelling it (or {@code useBlock = FALSE}) skips {@code BlockState#attack},
 * {@code useItem = FALSE} skips starting to mine the block, in creative cancelling skips breaking the block. The packet to the server
 * is still sent, like on NeoForge.</li>
 * <li>{@code CLIENT_HOLD} every tick while mining: {@code useItem = FALSE} stops the progress for that tick.</li>
 * </ul>
 * NeoForge fires the creative {@code START} event inside the prediction lambda; it's fired right before {@code startPrediction} here
 * (which runs the lambda synchronously) and handed to the lambda injections in {@link #ae2$pendingLeftClick}.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeLeftClickMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private float destroyProgress;

    @Unique
    private PlayerInteractEvent.@Nullable LeftClickBlock ae2$pendingLeftClick;

    @Unique
    private PlayerInteractEvent.LeftClickBlock ae2$fireLeftClick(BlockPos pos, Direction direction, PlayerInteractEvent.LeftClickBlock.Action action) {
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.LeftClickBlock(minecraft.player, pos, direction, action));
    }

    @Inject(method = {"startDestroyBlock", "continueDestroyBlock"}, at = @At(value = "INVOKE", ordinal = 0,
          target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;startPrediction(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/multiplayer/prediction/PredictiveAction;)V"))
    private void ae2$fireCreativeStart(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        ae2$pendingLeftClick = ae2$fireLeftClick(pos, direction, PlayerInteractEvent.LeftClickBlock.Action.START);
    }

    @Inject(method = "startDestroyBlock", at = @At(value = "INVOKE", ordinal = 1,
          target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;startPrediction(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/multiplayer/prediction/PredictiveAction;)V"))
    private void ae2$fireSurvivalStart(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        ae2$pendingLeftClick = ae2$fireLeftClick(pos, direction, PlayerInteractEvent.LeftClickBlock.Action.START);
    }

    @Inject(method = {"startDestroyBlock", "continueDestroyBlock"}, at = @At("RETURN"))
    private void ae2$clearPending(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        ae2$pendingLeftClick = null;
    }

    /**
     * Creative: a cancelled event keeps the block from being broken.
     */
    @WrapOperation(method = {"lambda$startDestroyBlock$0", "lambda$continueDestroyBlock$0"}, at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;destroyBlock(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean ae2$creativeDestroy(MultiPlayerGameMode gameMode, BlockPos pos, Operation<Boolean> original) {
        if (ae2$pendingLeftClick != null && ae2$pendingLeftClick.isCanceled()) {
            return false;
        }
        return original.call(gameMode, pos);
    }

    /**
     * Survival: {@code useItem = FALSE} only sends the start packet (after attacking the block unless {@code useBlock = FALSE}).
     */
    @Inject(method = "lambda$startDestroyBlock$1", at = @At("HEAD"), cancellable = true)
    private void ae2$survivalStart(BlockState state, BlockPos pos, Direction direction, int sequence, CallbackInfoReturnable<Packet<?>> cir) {
        PlayerInteractEvent.LeftClickBlock event = ae2$pendingLeftClick;
        if (event != null && event.getUseItem() == TriState.FALSE) {
            if (!state.isAir() && destroyProgress == 0.0F && event.getUseBlock() != TriState.FALSE) {
                state.attack(minecraft.level, pos, minecraft.player);
            }
            cir.setReturnValue(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, pos, direction, sequence));
        }
    }

    @WrapOperation(method = "lambda$startDestroyBlock$1", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/world/level/block/state/BlockState;attack(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V"))
    private void ae2$survivalAttack(BlockState state, Level level, BlockPos pos, Player player, Operation<Void> original) {
        if (ae2$pendingLeftClick == null || ae2$pendingLeftClick.getUseBlock() != TriState.FALSE) {
            original.call(state, level, pos, player);
        }
    }

    @Inject(method = "continueDestroyBlock", cancellable = true, at = @At(value = "INVOKE", ordinal = 1, shift = At.Shift.AFTER,
          target = "Lnet/minecraft/client/tutorial/Tutorial;onDestroyBlock(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;F)V"))
    private void ae2$fireClientHold(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (ae2$fireLeftClick(pos, direction, PlayerInteractEvent.LeftClickBlock.Action.CLIENT_HOLD).getUseItem() == TriState.FALSE) {
            cir.setReturnValue(true);
        }
    }
}
