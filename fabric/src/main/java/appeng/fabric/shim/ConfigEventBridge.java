package appeng.fabric.shim;

import fuzs.forgeconfigapiport.fabric.api.v5.ModConfigEvents;
import java.util.ArrayList;
import java.util.List;
import appeng.shim.neoforged.fml.event.config.ModConfigEvent;
import org.jspecify.annotations.Nullable;

/**
 * Fires NeoForge's {@link ModConfigEvent}s on the mod buses of the shim mods from Forge Config API Port's config events.
 * <p>
 * Forge Config API Port loads client and common configs as soon as they are registered, i.e. while the mod is being constructed, before the mod could
 * register its listeners (on NeoForge they are loaded after all mods have been constructed). So the events fired during construction are held back
 * until {@link #finishConstruction()}.
 */
public final class ConfigEventBridge {

    private record PendingEvent(FabricModContainer container, ModConfigEvent event) {
    }

    private static @Nullable List<PendingEvent> pending = new ArrayList<>();

    private ConfigEventBridge() {
    }

    /**
     * Forwards Forge Config API Port's events for the mod's configs, called before the mod is constructed.
     */
    public static void register(FabricModContainer container) {
        String modId = container.getModId();
        ModConfigEvents.loading(modId).register(config -> post(container, new ModConfigEvent.Loading(config)));
        ModConfigEvents.reloading(modId).register(config -> post(container, new ModConfigEvent.Reloading(config)));
        ModConfigEvents.unloading(modId).register(config -> post(container, new ModConfigEvent.Unloading(config)));
    }

    /**
     * Posts the events held back while the mods were constructed, called once all of them have been constructed.
     */
    public static void finishConstruction() {
        List<PendingEvent> events;
        synchronized (ConfigEventBridge.class) {
            events = pending;
            pending = null;
        }
        if (events != null) {
            for (PendingEvent event : events) {
                event.container().getEventBus().post(event.event());
            }
        }
    }

    private static void post(FabricModContainer container, ModConfigEvent event) {
        synchronized (ConfigEventBridge.class) {
            if (pending != null) {
                pending.add(new PendingEvent(container, event));
                return;
            }
        }
        container.getEventBus().post(event);
    }
}
