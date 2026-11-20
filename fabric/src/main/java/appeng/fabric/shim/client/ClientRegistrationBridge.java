package appeng.fabric.shim.client;

import java.util.Map;

import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;

import appeng.shim.neoforged.fml.ModLoader;
import appeng.shim.neoforged.neoforge.client.CustomEnvironmentEffectsRendererManager;
import appeng.shim.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import appeng.shim.neoforged.neoforge.client.event.InitializeClientRegistriesEvent;
import appeng.shim.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import appeng.shim.neoforged.neoforge.client.gui.ClientTooltipComponentManager;

/**
 * Fires NeoForge's client registration events that have no counterpart in Mekanism's {@link ClientShimLoader} and maps them onto
 * Fabric/vanilla: client registries, tooltip component factories, range select item model properties, custom environment effect
 * renderers (spatial storage sky/clouds/weather) and the dependencies between client reload listeners.
 */
public final class ClientRegistrationBridge {

    private ClientRegistrationBridge() {
    }

    /**
     * Fired first: NeoForge fires {@link InitializeClientRegistriesEvent} during {@code Minecraft}'s construction, before the other
     * client registration events and the initial resource load.
     */
    public static void initClientRegistries() {
        ModLoader.postEvent(new InitializeClientRegistriesEvent());
    }

    public static void register() {
        // NeoForge fires it from RangeSelectItemModelProperties.bootstrap(); that ran before the mods were constructed on Fabric
        ModLoader.postEvent(new RegisterRangeSelectItemModelPropertyEvent(RangeSelectItemModelProperties.ID_MAPPER));

        ClientTooltipComponentManager.init();
        // NeoForge consults the manager in ClientTooltipComponent.create(TooltipComponent) for components vanilla doesn't know
        ClientTooltipComponentCallback.EVENT.register(ClientTooltipComponentManager::createClientTooltipComponent);

        CustomEnvironmentEffectsRendererManager.init();

        ClientCommandBridge.register();
    }

    /**
     * Passes the dependencies added with {@link AddClientReloadListenersEvent#addDependency} on to Fabric's listener ordering.
     */
    public static void applyReloadListenerDependencies(AddClientReloadListenersEvent event) {
        ResourceLoader loader = ResourceLoader.get(PackType.CLIENT_RESOURCES);
        for (Map.Entry<Identifier, Identifier> dependency : event.getDependencies()) {
            loader.addListenerOrdering(dependency.getKey(), dependency.getValue());
        }
    }
}
