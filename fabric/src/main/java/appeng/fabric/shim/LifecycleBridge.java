package appeng.fabric.shim;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.WritableRegistry;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import appeng.shim.neoforged.fml.ModLoader;
import appeng.shim.neoforged.neoforge.common.NeoForge;
import appeng.shim.neoforged.neoforge.common.util.FakePlayerFactory;
import appeng.shim.neoforged.neoforge.event.RegisterGameTestsEvent;
import appeng.shim.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * Fires NeoForge's server lifecycle and game test events that the other bridges don't, and runs NeoForge's cleanup for the shim's utilities.
 */
public final class LifecycleBridge {

    /**
     * Phase of {@code SERVER_STARTING} that runs after the default phase, in which the shim sets the current server and (on the dedicated server)
     * fires the IMC events, and after Forge Config API Port loaded the server configs, like NeoForge's {@link ServerAboutToStartEvent}.
     */
    private static final Identifier ABOUT_TO_START_PHASE = Identifier.fromNamespaceAndPath("ae2_shim", "about_to_start");

    private LifecycleBridge() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTING.addPhaseOrdering(Event.DEFAULT_PHASE, ABOUT_TO_START_PHASE);
        ServerLifecycleEvents.SERVER_STARTING.register(ABOUT_TO_START_PHASE, server -> NeoForge.EVENT_BUS.post(new ServerAboutToStartEvent(server)));
        ServerLevelEvents.UNLOAD.register((server, level) -> FakePlayerFactory.unloadLevel(level));
    }

    /**
     * Equivalent of NeoForge's {@code GameTestHooks.isGametestEnabled()}: in a development environment, or when running Fabric API's game tests.
     */
    public static boolean isGameTestEnabled() {
        return FabricLoader.getInstance().isDevelopmentEnvironment() || Boolean.getBoolean("fabric-api.gametest")
              || Boolean.getBoolean("neoforge.enableGameTest");
    }

    /**
     * Fires {@link RegisterGameTestsEvent} while the test registries are loaded from the data packs, before they are frozen (called by
     * {@code RegistryDataLoaderMixin}, like NeoForge's patch of {@code RegistryDataLoader}).
     */
    public static void registerGameTests(WritableRegistry<TestEnvironmentDefinition<?>> environments, WritableRegistry<GameTestInstance> tests) {
        ModLoader.postEvent(new RegisterGameTestsEvent(environments, tests));
    }
}
