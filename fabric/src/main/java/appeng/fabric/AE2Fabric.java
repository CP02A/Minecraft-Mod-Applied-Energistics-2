package appeng.fabric;

import net.fabricmc.api.ModInitializer;

import appeng.fabric.shim.ShimModLoader;

/**
 * Fabric main entrypoint of AE2. AE2 itself is constructed by the shim's mod loader via its {@code ae2_shim} /
 * {@code ae2_shim_client} entrypoints ({@link AE2ShimMod}, {@link AE2ShimClientMod}).
 */
public class AE2Fabric implements ModInitializer {

    @Override
    public void onInitialize() {
        ShimModLoader.loadAll();
    }
}
