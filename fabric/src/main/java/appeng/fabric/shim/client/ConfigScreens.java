package appeng.fabric.shim.client;

import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

import appeng.shim.neoforged.fml.ModContainer;

/**
 * NeoForge's {@code ConfigurationScreen(ModContainer, Screen)} constructor on Fabric: Forge Config API Port's
 * {@link ConfigurationScreen} takes the mod id instead. Calls in AE2's sources are rewritten to this factory when they
 * are copied (see {@code patchedConstructorRewrites} in fabric/build.gradle).
 */
public final class ConfigScreens {
    private ConfigScreens() {
    }

    public static ConfigurationScreen configurationScreen(ModContainer container, Screen parent) {
        return new ConfigurationScreen(container.getModId(), parent);
    }
}
