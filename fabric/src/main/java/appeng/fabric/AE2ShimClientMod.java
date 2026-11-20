package appeng.fabric;

import appeng.client.AppEngClient;
import appeng.fabric.shim.ShimModInitializer;
import appeng.shim.neoforged.bus.api.IEventBus;
import appeng.shim.neoforged.fml.ModContainer;

/**
 * Constructs AE2's NeoForge style client mod class ({@code @Mod(value = "ae2", dist = CLIENT)}).
 */
public class AE2ShimClientMod implements ShimModInitializer {

    @Override
    public void construct(ModContainer container, IEventBus modEventBus) {
        new AppEngClient(modEventBus, container);
    }
}
