package appeng.fabric.shim;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.world.InteractionResult;
import appeng.shim.neoforged.bus.api.EventPriority;
import appeng.shim.neoforged.neoforge.common.NeoForge;
import appeng.shim.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Lets Fabric mods (protection mods in particular) cancel the server side {@link PlayerInteractEvent.LeftClickBlock} events that mods fire themselves
 * through {@code CommonHooks#onLeftClickBlock} (AE2 fires it when a part of a cable bus is left-clicked, which doesn't go through vanilla's block
 * breaking): Fabric API's {@link AttackBlockCallback} is invoked for them, and a result other than {@code PASS} cancels the event, like Fabric does for
 * vanilla's block attacks. The loader doesn't fire the event for vanilla's server side block breaking, so this doesn't invoke the callback twice (should
 * that change, the guard below prevents a callback -> event -> callback loop).
 */
public final class LeftClickBlockBridge {

    private static final ThreadLocal<Boolean> INVOKING = ThreadLocal.withInitial(() -> false);

    private LeftClickBlockBridge() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.LeftClickBlock.class, LeftClickBlockBridge::onLeftClickBlock);
    }

    private static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || event.getFace() == null) {
            return;
        }
        if (INVOKING.get()) {
            return;
        }
        InteractionResult result;
        INVOKING.set(true);
        try {
            result = AttackBlockCallback.EVENT.invoker().interact(event.getEntity(), event.getLevel(), event.getHand(), event.getPos(), event.getFace());
        } finally {
            INVOKING.set(false);
        }
        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
        }
    }
}
