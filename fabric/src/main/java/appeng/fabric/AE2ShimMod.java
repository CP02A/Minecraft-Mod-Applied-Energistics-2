package appeng.fabric;

import appeng.core.AppEngServer;
import appeng.fabric.shim.ShimModInitializer;
import appeng.shim.neoforged.api.distmarker.Dist;
import appeng.shim.neoforged.bus.api.IEventBus;
import appeng.shim.neoforged.fml.ModContainer;
import appeng.shim.neoforged.fml.loading.FMLEnvironment;

/**
 * Constructs AE2's NeoForge style mod class on the dedicated server ({@code @Mod(value = "ae2", dist =
 * DEDICATED_SERVER)}). On the client, {@link AE2ShimClientMod} constructs {@code AppEngClient} instead.
 */
public class AE2ShimMod implements ShimModInitializer {

    @Override
    public void construct(ModContainer container, IEventBus modEventBus) {
        if (FMLEnvironment.getDist() == Dist.DEDICATED_SERVER) {
            new AppEngServer(modEventBus, container);
        }
    }
}
