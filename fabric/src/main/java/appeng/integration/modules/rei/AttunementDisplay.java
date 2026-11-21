package appeng.integration.modules.rei;

import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import net.minecraft.network.chat.Component;

import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;

public class AttunementDisplay extends BasicDisplay {

    public AttunementDisplay(List<EntryIngredient> inputs, List<EntryIngredient> outputs, Component... description) {
        super(inputs, outputs);

        for (var input : inputs) {
            for (var entry : input) {
                entry.tooltip(description);
            }
        }
    }

    @Override
    public CategoryIdentifier<?> getCategoryIdentifier() {
        return CategoryIds.ATTUNEMENT;
    }

    /**
     * Client side only (AE2 adds its displays from the recipes it syncs to the client), so not serializable.
     */
    @Override
    public @Nullable DisplaySerializer<? extends Display> getSerializer() {
        return null;
    }
}
