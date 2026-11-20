/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.fml.loading.moddiscovery;

import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import appeng.shim.neoforged.neoforgespi.language.IModInfo;

/**
 * AE2 shim: The information about a loaded mod, as listed by {@link appeng.shim.neoforged.fml.loading.LoadingModList}. Provided by the loader for
 * all of its mods.
 */
public class ModInfo implements IModInfo {

    private final String modId;
    private final String displayName;
    private final String description;
    private final String version;

    public ModInfo(String modId, String displayName, String description, String version) {
        this.modId = modId;
        this.displayName = displayName;
        this.description = description;
        this.version = version;
    }

    @Override
    public String getModId() {
        return modId;
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public ArtifactVersion getVersion() {
        return new DefaultArtifactVersion(version);
    }

    @Override
    public String toString() {
        return "ModInfo[" + modId + " " + version + "]";
    }
}
