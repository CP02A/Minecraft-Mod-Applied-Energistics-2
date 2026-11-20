/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.registries.datamaps.builtin;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import appeng.shim.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * AE2 shim: Subset of NeoForge's built-in data maps. Registered by the loader, which also applies them to the vanilla logic.
 * <p>
 * The ids use the {@code ae2_shim} namespace instead of {@code neoforge} (so another mod's NeoForge shim can't load AE2's entries a second time):
 * the Fabric build moves {@code data/neoforge/data_maps/} to {@code data/ae2_shim/data_maps/}.
 */
public class NeoForgeDataMaps {

    /**
     * The {@linkplain VillagerProfession} data map that replaces the hardcoded map in {@code GiveGiftToHero}.
     * <p>
     * The location of this data map is {@code ae2_shim/data_maps/villager_profession/raid_hero_gifts.json}, and the values are objects with 1 field:
     * <ul>
     * <li>{@code loot_table}, the path to the loot table that the villager gives to the player after a raid finishes</li>
     * </ul>
     */
    public static final DataMapType<VillagerProfession, RaidHeroGift> RAID_HERO_GIFTS = DataMapType.builder(
            id("raid_hero_gifts"), Registries.VILLAGER_PROFESSION, RaidHeroGift.CODEC).synced(RaidHeroGift.LOOT_TABLE_CODEC, false).build();

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath("ae2_shim", name);
    }

    private NeoForgeDataMaps() {
    }
}
