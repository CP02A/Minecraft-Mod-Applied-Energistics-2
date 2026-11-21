package appeng.fabric;

import com.mojang.logging.LogUtils;

import org.slf4j.Logger;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

import appeng.fabric.shim.ShimModLoader;

/**
 * Fabric main entrypoint of AE2. AE2 itself is constructed by the shim's mod loader via its {@code ae2_shim} /
 * {@code ae2_shim_client} entrypoints ({@link AE2ShimMod}, {@link AE2ShimClientMod}).
 */
public class AE2Fabric implements ModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Dev launch smoke test (see docs/testing.md): with {@code -Dappeng.fabric.stopAfterStart=true} in a development
     * environment, the server stops as soon as it has started. Used by {@code :fabric:runCompatServer} and
     * {@code :fabric:runServer -Pae2StopAfterStart}. Has no effect in production.
     */
    public static final String STOP_AFTER_START_PROPERTY = "appeng.fabric.stopAfterStart";

    @Override
    public void onInitialize() {
        ShimModLoader.loadAll();

        if (FabricLoader.getInstance().isDevelopmentEnvironment() && Boolean.getBoolean(STOP_AFTER_START_PROPERTY)) {
            ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                LOGGER.info("ae2: server started, stopping ({})", STOP_AFTER_START_PROPERTY);
                server.halt(false);
            });
        }
    }
}
