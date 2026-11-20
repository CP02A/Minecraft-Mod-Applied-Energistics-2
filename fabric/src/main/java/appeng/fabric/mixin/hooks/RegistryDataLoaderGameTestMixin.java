package appeng.fabric.mixin.hooks;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryLoadTask;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import appeng.fabric.shim.LifecycleBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fires NeoForge's {@code RegisterGameTestsEvent} when the game test registries are loaded from the data packs, before they are frozen, like
 * NeoForge's patch of {@code RegistryDataLoader} (and Fabric API's game test module, which registers its tests at the same point).
 */
@Mixin(RegistryDataLoader.class)
public abstract class RegistryDataLoaderGameTestMixin {

    /**
     * Set while the registries are loaded from resources (not received from a server), which is when the test registries are loaded.
     */
    @Unique
    private static final AtomicBoolean ae2$loadingFromResources = new AtomicBoolean();

    @Inject(method = "load(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/List;Ljava/util/List;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;",
          at = @At("HEAD"))
    private static void ae2$loadFromResources(ResourceManager resourceManager, List<HolderLookup.RegistryLookup<?>> contextRegistries,
          List<RegistryDataLoader.RegistryData<?>> registriesToLoad, Executor executor, CallbackInfoReturnable<CompletableFuture<RegistryAccess.Frozen>> cir) {
        ae2$loadingFromResources.set(registriesToLoad.stream().anyMatch(data -> data.key() == Registries.TEST_INSTANCE));
    }

    // The lambda that freezes the loaded registries once all of them have been loaded
    @Inject(method = "lambda$load$2(Ljava/util/List;Ljava/util/Map;Ljava/lang/Void;)Lnet/minecraft/core/RegistryAccess$Frozen;", at = @At("HEAD"))
    @SuppressWarnings("unchecked")
    private static void ae2$registerGameTests(List<RegistryLoadTask<?>> loadTasks, Map<ResourceKey<?>, Exception> loadingErrors, Void ignored,
          CallbackInfoReturnable<RegistryAccess.Frozen> cir) {
        if (!ae2$loadingFromResources.getAndSet(false) || !LifecycleBridge.isGameTestEnabled()) {
            return;
        }
        WritableRegistry<TestEnvironmentDefinition<?>> environments = null;
        WritableRegistry<GameTestInstance> tests = null;
        for (RegistryLoadTask<?> task : loadTasks) {
            WritableRegistry<?> registry = ((RegistryLoadTaskAccessor) task).ae2$getRegistry();
            if (registry.key() == Registries.TEST_ENVIRONMENT) {
                environments = (WritableRegistry<TestEnvironmentDefinition<?>>) registry;
            } else if (registry.key() == Registries.TEST_INSTANCE) {
                tests = (WritableRegistry<GameTestInstance>) registry;
            }
        }
        if (environments != null && tests != null) {
            LifecycleBridge.registerGameTests(environments, tests);
        }
    }
}
