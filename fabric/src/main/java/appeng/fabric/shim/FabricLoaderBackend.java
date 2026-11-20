package appeng.fabric.shim;

import java.nio.file.Path;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import appeng.shim.neoforged.api.distmarker.Dist;
import appeng.shim.neoforged.fml.loading.moddiscovery.ModInfo;
import appeng.shim.neoforged.neoforge.shim.LoaderBackend;

/**
 * Fabric Loader backed implementation of the shim's {@code FMLLoader}. Only uses Fabric Loader: it is called by mixin config plugins (AE2's
 * {@code ConfigPlugin}) before Minecraft classes may be loaded.
 */
public class FabricLoaderBackend implements LoaderBackend {

    @Override
    public Dist getDist() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT ? Dist.CLIENT : Dist.DEDICATED_SERVER;
    }

    @Override
    public boolean isProduction() {
        return !FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public Path getGameDir() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public List<ModInfo> getMods() {
        return FabricLoader.getInstance().getAllMods().stream().map(mod -> {
            ModMetadata metadata = mod.getMetadata();
            return new ModInfo(metadata.getId(), metadata.getName(), metadata.getDescription(), metadata.getVersion().getFriendlyString());
        }).toList();
    }
}
