package appeng.fabric.mixin.client;

import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NeoForge's {@code IItemExtension#shouldCauseReequipAnimation} when the held item changed to a different item (Fabric API only asks
 * {@code FabricItem#allowComponentsUpdateAnimation} when the item stayed the same, which the member prefixing bridges to the shim hook in AE2's items, see {@code ItemHookBridges}): if the old item doesn't
 * want the animation, the new stack is shown right away. Mirrors NeoForge's {@code ClientHooks#shouldCauseReequipAnimation}, including the main hand slot
 * tracking.
 */
@Mixin(FirstPersonHandsAndItems.class)
public abstract class FirstPersonHandsAndItemsMixin {

    @Shadow
    private ItemStack mainHandItem;
    @Shadow
    private ItemStack offHandItem;
    @Unique
    private int ae2$slotMainHand;

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isHandsBusy()Z"))
    private void ae2$reequipAnimation(LocalPlayer player, CallbackInfo ci) {
        if (player.isHandsBusy()) {
            return;
        }
        int slot = player.getInventory().getSelectedSlot();
        boolean slotChanged = slot != ae2$slotMainHand;
        ae2$slotMainHand = slot;
        ItemStack nextMainHand = player.getMainHandItem();
        if (ae2$suppressItemChange(mainHandItem, nextMainHand, slotChanged)) {
            mainHandItem = nextMainHand;
        }
        ItemStack nextOffHand = player.getOffhandItem();
        if (ae2$suppressItemChange(offHandItem, nextOffHand, false)) {
            offHandItem = nextOffHand;
        }
    }

    @Unique
    private static boolean ae2$suppressItemChange(ItemStack from, ItemStack to, boolean slotChanged) {
        //Same item: handled by Fabric API; empty stacks always animate
        return from != to && !from.isEmpty() && !to.isEmpty() && !to.is(from.getItem()) && !from.getItem().shouldCauseReequipAnimation(from, to, slotChanged);
    }
}
