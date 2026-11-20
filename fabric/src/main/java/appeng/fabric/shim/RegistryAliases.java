package appeng.fabric.shim;

import java.util.Map;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import appeng.shim.neoforged.neoforge.common.NeoForgeMod;

/**
 * Read-only aliases from NeoForge's registry ids to the {@code ae2_shim:} ids the shim registers the same entries under, so data files
 * written for NeoForge keep working without the shim registering anything in the {@code neoforge} namespace (isolation rule 3).
 * <p>
 * Currently: the environment attributes {@code neoforge:custom_weather_effects|custom_clouds|custom_skybox} used by AE2's spatial
 * storage biome ({@code data/ae2/worldgen/biome/spatial_storage.json}). Applied by {@code MappedRegistryAliasMixin} to lookups by
 * {@link Identifier} (which is what registry codecs such as {@code EnvironmentAttributes.CODEC} use); an alias is only followed when the
 * registry has no entry with the NeoForge id itself (e.g. registered by another mod's shim). Encoding always writes the
 * {@code ae2_shim:} ids.
 */
public final class RegistryAliases {

    private static final Map<Identifier, Identifier> ENVIRONMENT_ATTRIBUTES = Map.of(
          neoforge("custom_weather_effects"), NeoForgeMod.CUSTOM_WEATHER_EFFECTS_ATTRIBUTE.getId(),
          neoforge("custom_clouds"), NeoForgeMod.CUSTOM_CLOUDS_ATTRIBUTE.getId(),
          neoforge("custom_skybox"), NeoForgeMod.CUSTOM_SKYBOX_ATTRIBUTE.getId());

    private RegistryAliases() {
    }

    /**
     * {@return the id the given id is an alias of in the registry, or {@code null} if it is not an alias}
     */
    public static Identifier resolve(ResourceKey<? extends Registry<?>> registry, Identifier id) {
        if (registry == Registries.ENVIRONMENT_ATTRIBUTE && id.getNamespace().equals(NeoForgeMod.MOD_ID)) {
            return ENVIRONMENT_ATTRIBUTES.get(id);
        }
        return null;
    }

    private static Identifier neoforge(String path) {
        return Identifier.fromNamespaceAndPath(NeoForgeMod.MOD_ID, path);
    }
}
