package appeng.fabric.shim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Lifecycle;
import fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.event.registry.FabricRegistry;
import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import appeng.shim.neoforged.api.distmarker.Dist;
import appeng.shim.neoforged.fml.ModContainer;
import appeng.shim.neoforged.fml.ModList;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import appeng.shim.neoforged.neoforge.common.crafting.ICustomIngredient;
import appeng.shim.neoforged.neoforge.fluids.FluidType;
import appeng.shim.neoforged.neoforge.registries.callback.AddCallback;
import appeng.shim.neoforged.neoforge.registries.callback.BakeCallback;
import appeng.shim.neoforged.neoforge.registries.callback.RegistryCallback;
import appeng.shim.neoforged.neoforge.server.ServerLifecycleHooks;
import appeng.shim.neoforged.neoforge.shim.ShimBackend;
import org.jspecify.annotations.Nullable;

/**
 * Fabric implementation of the shim's core loader services.
 */
public class FabricShimBackend implements ShimBackend {

    private record RegistrySettings<T>(boolean sync, List<RegistryCallback<T>> callbacks) {
    }

    private static final Map<Registry<?>, RegistrySettings<?>> REGISTRY_SETTINGS = new ConcurrentHashMap<>();
    private static final List<Registry<?>> BAKE_ON_COMPLETION = new CopyOnWriteArrayList<>();
    private static final Map<Registry<?>, List<BakeCallback<?>>> ADDED_BAKE_CALLBACKS = new ConcurrentHashMap<>();
    private static volatile boolean registriesBaked;
    private static final Map<ResourceKey<?>, List<BakeCallback<?>>> DATAPACK_BAKE_CALLBACKS = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<?>, Identifier> DATAPACK_DEFAULT_KEYS = new ConcurrentHashMap<>();

    /**
     * The shim's NeoForge registries (with whether they are synced), kept out of the root registry until the registry events have run: vanilla
     * reports every root registry that is still empty when it validates them ("Registry ... was empty after loading"), and some of them never
     * get entries on Fabric (e.g. entity data serializers). See {@link #registerFilledShimRegistries()}.
     */
    private static final Map<Registry<?>, Boolean> PENDING_SHIM_REGISTRIES = new LinkedHashMap<>();

    @Override
    public synchronized <T> Registry<T> createRegistry(ResourceKey<Registry<T>> key, boolean sync) {
        MappedRegistry<T> registry = new MappedRegistry<>(key, Lifecycle.stable());
        PENDING_SHIM_REGISTRIES.put(registry, sync);
        return registry;
    }

    /**
     * {@return the shim's registries that aren't in the root registry yet} The registry events are fired for them too.
     */
    public static synchronized List<Registry<?>> pendingShimRegistries() {
        return List.copyOf(PENDING_SHIM_REGISTRIES.keySet());
    }

    /**
     * Adds the shim's registries that got entries from the registry events to the root registry (synced ones with Fabric's registry sync). Empty
     * ones stay out: they have nothing to sync, and vanilla would report them as empty.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static synchronized void registerFilledShimRegistries() {
        PENDING_SHIM_REGISTRIES.forEach((registry, sync) -> {
            if (registry.keySet().isEmpty()) {
                return;
            }
            FabricRegistryBuilder builder = FabricRegistryBuilder.from((MappedRegistry) registry);
            if (sync) {
                builder.attribute(RegistryAttribute.SYNCED);
            }
            builder.buildAndRegister();
        });
        PENDING_SHIM_REGISTRIES.clear();
    }

    @Override
    public <T> void configureRegistry(Registry<T> registry, boolean sync, List<RegistryCallback<T>> callbacks) {
        REGISTRY_SETTINGS.put(registry, new RegistrySettings<>(sync, callbacks));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerRootRegistry(Registry<?> registry) {
        RegistrySettings<?> settings = REGISTRY_SETTINGS.get(registry);
        FabricRegistryBuilder builder = FabricRegistryBuilder.from((MappedRegistry) registry);
        if (settings != null && settings.sync()) {
            builder.attribute(RegistryAttribute.SYNCED);
        }
        builder.buildAndRegister();
        if (settings != null) {
            for (RegistryCallback<?> callback : settings.callbacks()) {
                if (callback instanceof AddCallback addCallback) {
                    registerAddCallback((Registry) registry, addCallback);
                } else if (callback instanceof BakeCallback) {
                    BAKE_ON_COMPLETION.add(registry);
                }
            }
        }
    }

    private static <T> void registerAddCallback(Registry<T> registry, AddCallback<T> callback) {
        RegistryEntryAddedCallback.event(registry).register((rawId, id, value) -> callback.onAdd(registry, rawId, ResourceKey.create(registry.key(), id), value));
    }

    /**
     * Invokes the bake callbacks of the registries created via NeoForge's registry builder, called once all registration has completed.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void bakeRegistries() {
        registriesBaked = true;
        ADDED_BAKE_CALLBACKS.forEach((registry, callbacks) -> callbacks.forEach(callback -> ((BakeCallback) callback).onBake(registry)));
        for (Registry<?> registry : BAKE_ON_COMPLETION) {
            RegistrySettings<?> settings = REGISTRY_SETTINGS.get(registry);
            if (settings != null) {
                for (RegistryCallback<?> callback : settings.callbacks()) {
                    if (callback instanceof BakeCallback bakeCallback) {
                        bakeCallback.onBake(registry);
                    }
                }
            }
        }
    }

    @Override
    public <T> void addRegistryCallback(Registry<T> registry, RegistryCallback<T> callback) {
        if (callback instanceof AddCallback<T> addCallback) {
            registerAddCallback(registry, addCallback);
        } else if (callback instanceof BakeCallback<T> bakeCallback) {
            if (registriesBaked) {
                bakeCallback.onBake(registry);
            } else {
                ADDED_BAKE_CALLBACKS.computeIfAbsent(registry, r -> new CopyOnWriteArrayList<>()).add(bakeCallback);
            }
        }
        //Clear callbacks: Fabric doesn't clear registries
    }

    @Override
    public <T> void addAlias(Registry<T> registry, Identifier from, Identifier to) {
        ((FabricRegistry) registry).addAlias(from, to);
    }

    @Override
    public Ingredient toVanilla(ICustomIngredient ingredient) {
        return new ShimCustomIngredient(ingredient).toVanilla();
    }

    @Nullable
    @Override
    public ICustomIngredient getCustomIngredient(Ingredient ingredient) {
        return ingredient.getCustomIngredient() instanceof ShimCustomIngredient custom ? custom.custom() : null;
    }

    @Override
    public boolean isSimple(Ingredient ingredient) {
        CustomIngredient custom = ingredient.getCustomIngredient();
        if (custom == null) {
            return true;
        } else if (custom instanceof ShimCustomIngredient shim) {
            return shim.custom().isSimple();
        }
        return !custom.requiresTesting();
    }

    @Override
    public FluidType getFallbackFluidType(Fluid fluid) {
        FluidType.Properties properties = FluidType.Properties.create();
        if (fluid == Fluids.EMPTY) {
            properties.descriptionId("block.minecraft.air");
        } else {
            FluidVariant variant = FluidVariant.of(fluid);
            properties.descriptionId(fluid.defaultFluidState().createLegacyBlock().getBlock().getDescriptionId())
                  .lightLevel(FluidVariantAttributes.getLuminance(variant))
                  .temperature(FluidVariantAttributes.getTemperature(variant))
                  .viscosity(FluidVariantAttributes.getViscosity(variant, null));
            if (FluidVariantAttributes.isLighterThanAir(variant)) {
                properties.density(-1000);
            }
        }
        return new FluidType(properties);
    }

    @Override
    public Dist getDist() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT ? Dist.CLIENT : Dist.DEDICATED_SERVER;
    }

    @Override
    public boolean isProduction() {
        return !FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public boolean isOnServerThread() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null && server.isSameThread();
    }

    @Override
    public Path getGameDirectory() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public Path getConfigDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public ModList getModList() {
        return FabricModList.INSTANCE;
    }

    @Override
    public void registerConfig(ModContainer container, ModConfig.Type type, IConfigSpec spec, @Nullable String fileName) {
        if (fileName == null) {
            ConfigRegistry.INSTANCE.register(container.getModId(), type, spec);
        } else {
            ConfigRegistry.INSTANCE.register(container.getModId(), type, spec, fileName);
        }
    }

    @Nullable
    @Override
    public String getLastKnownUsername(UUID uuid) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return null;
        }
        return server.services().nameToIdCache().get(uuid).map(NameAndId::name).orElse(null);
    }

    @Override
    public <T> void addDatapackRegistry(ResourceKey<Registry<T>> key, Codec<T> codec, @Nullable Codec<T> networkCodec, boolean reloadable,
          List<RegistryCallback<T>> callbacks, @Nullable Identifier defaultKey) {
        if (defaultKey != null) {
            DATAPACK_DEFAULT_KEYS.put(key, defaultKey);
        }
        List<BakeCallback<?>> bakeCallbacks = callbacks.stream().<BakeCallback<?>>mapMulti((callback, consumer) -> {
            if (callback instanceof BakeCallback<T> bakeCallback) {
                consumer.accept(bakeCallback);
            }
        }).toList();
        if (!bakeCallbacks.isEmpty()) {
            DATAPACK_BAKE_CALLBACKS.put(key, bakeCallbacks);
        }
        if (reloadable) {
            DynamicRegistries.registerReloadable(key, codec);
        } else if (networkCodec == null) {
            DynamicRegistries.register(key, codec);
        } else {
            DynamicRegistries.registerSynced(key, codec, networkCodec);
        }
    }

    /**
     * {@return the default key of a datapack registry (NeoForge's {@code RegistryBuilder#defaultKey}), or {@code null} if it has none} Used by
     * {@code RegistryLoadTaskMixin} to create the loaded registry as a defaulted registry, like NeoForge's patch of {@code RegistryLoadTask}.
     */
    @Nullable
    public static Identifier datapackDefaultKey(ResourceKey<?> registryKey) {
        return DATAPACK_DEFAULT_KEYS.get(registryKey);
    }

    /**
     * Invokes the bake callbacks of datapack registries, called when a registry gets frozen (NeoForge calls them from {@code MappedRegistry#freeze}, which
     * vanilla calls once a datapack registry has been loaded on the server or received by the client).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onRegistryFrozen(Registry<?> registry) {
        List<BakeCallback<?>> callbacks = DATAPACK_BAKE_CALLBACKS.get(registry.key());
        if (callbacks != null) {
            for (BakeCallback callback : callbacks) {
                callback.onBake(registry);
            }
        }
    }
}
