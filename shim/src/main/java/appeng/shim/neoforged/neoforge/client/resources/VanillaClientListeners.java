/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.client.resources;

import net.minecraft.resources.Identifier;

/**
 * Keys for vanilla {@link net.minecraft.server.packs.resources.PreparableReloadListener reload listeners}, used to specify dependency
 * ordering in the {@link appeng.shim.neoforged.neoforge.client.event.AddClientReloadListenersEvent}.
 *
 * <p>AE2 shim: The keys are the ones Fabric's resource loader uses for the vanilla client listeners
 * ({@code ResourceReloaderKeys.Client}), so dependencies on them can be passed on to Fabric unchanged. Vanilla listeners Fabric has no
 * key for (paletted textures, level extractor, GPU warnlist, regional compliances) and the {@code FIRST}/{@code LAST} sentinels are
 * omitted.
 */
public class VanillaClientListeners {
    public static final Identifier LANGUAGE = key("languages");

    public static final Identifier TEXTURES = key("textures");

    public static final Identifier SHADERS = key("shaders");

    public static final Identifier SOUNDS = key("sounds");

    public static final Identifier SPLASHES = key("splash_texts");

    public static final Identifier ATLASES = key("atlas");

    public static final Identifier FONTS = key("fonts");

    public static final Identifier GRASS_COLOR = key("grass_color");

    public static final Identifier FOLIAGE_COLOR = key("foliage_color");

    public static final Identifier DRY_FOLIAGE_COLOR = key("dry_foliage_color");

    public static final Identifier MODELS = key("models");

    public static final Identifier EQUIPMENT_ASSETS = key("equipment_assets");

    public static final Identifier ENTITY_RENDERER = key("entity_render_dispatcher");

    public static final Identifier BLOCK_ENTITY_RENDERER = key("block_entity_render_dispatcher");

    public static final Identifier PARTICLE_RESOURCES = key("particles");

    public static final Identifier GAME_RENDERER = key("game_renderer");

    public static final Identifier WAYPOINT_STYLES = key("waypoint_style");

    public static final Identifier CLOUD_RENDERER = key("cloud_renderer");

    private static Identifier key(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    private VanillaClientListeners() {
    }
}
