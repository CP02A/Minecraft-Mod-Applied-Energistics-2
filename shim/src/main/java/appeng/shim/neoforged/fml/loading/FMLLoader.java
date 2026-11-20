/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml.loading;

import java.nio.file.Path;
import java.util.ServiceLoader;
import appeng.shim.neoforged.api.distmarker.Dist;
import appeng.shim.neoforged.neoforge.shim.LoaderBackend;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: The subset of FML's loader information used by the shared code, backed by the loader through {@link LoaderBackend}.
 * <p>
 * Usable as early as on FML: mixin config plugins use it while the mixins are prepared, so it must not touch Minecraft classes or the shim's other
 * backends ({@link appeng.shim.neoforged.neoforge.shim.ShimServices}). There is always a current loader on Fabric.
 */
public final class FMLLoader {

    private static final class Holder {
        private static final FMLLoader INSTANCE = new FMLLoader(ServiceLoader.load(LoaderBackend.class, FMLLoader.class.getClassLoader())
              .findFirst()
              .orElseThrow(() -> new IllegalStateException("Missing NeoForge shim backend for " + LoaderBackend.class.getName())));
    }

    private final LoaderBackend backend;
    private @Nullable LoadingModList loadingModList;

    private FMLLoader(LoaderBackend backend) {
        this.backend = backend;
    }

    public static FMLLoader getCurrent() {
        return Holder.INSTANCE;
    }

    public static @Nullable FMLLoader getCurrentOrNull() {
        return Holder.INSTANCE;
    }

    public Dist getDist() {
        return backend.getDist();
    }

    public boolean isProduction() {
        return backend.isProduction();
    }

    public Path getGameDir() {
        return backend.getGameDir();
    }

    public synchronized LoadingModList getLoadingModList() {
        if (loadingModList == null) {
            loadingModList = new LoadingModList(backend.getMods());
        }
        return loadingModList;
    }
}
