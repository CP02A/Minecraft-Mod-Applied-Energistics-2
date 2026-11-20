/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package appeng.shim.neoforged.neoforge.common.extensions;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import appeng.shim.neoforged.neoforge.common.conditions.ICondition;
import org.jspecify.annotations.Nullable;

/**
 * AE2 shim: The conditional {@code accept} of NeoForge's {@code IRecipeOutputExtension}, injected into {@link RecipeOutput}.
 * <p>
 * Only data generation writes conditional recipes, and it only runs on NeoForge, so recipes with conditions are rejected here instead of silently
 * dropping the conditions.
 */
public interface IRecipeOutputExtension {

    /**
     * Generates a recipe with the given conditions.
     */
    default void accept(ResourceKey<Recipe<?>> key, Recipe<?> recipe, @Nullable AdvancementHolder advancement, ICondition... conditions) {
        if (conditions.length > 0) {
            throw new UnsupportedOperationException("Conditional recipe output is only supported by NeoForge's data generation: " + key);
        }
        ((RecipeOutput) this).accept(key, recipe, advancement);
    }
}
