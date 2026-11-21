package appeng.integration.modules.rei;

import org.jetbrains.annotations.Nullable;

import dev.architectury.fluid.FluidStack;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.EntryType;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;

import appeng.api.integrations.rei.IngredientConverter;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import appeng.shim.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * REI's fluid entries are Architectury FluidStacks, whose amounts are in the platform's unit: droplets on Fabric (81 per
 * millibucket). AE2's fluid amounts are millibuckets.
 */
public class FluidIngredientConverter implements IngredientConverter<FluidStack> {
    @Override
    public EntryType<FluidStack> getIngredientType() {
        return VanillaEntryTypes.FLUID;
    }

    private static long unitsPerMb() {
        return FluidStack.bucketAmount() / AEFluidKey.AMOUNT_BUCKET;
    }

    @Nullable
    @Override
    public EntryStack<FluidStack> getIngredientFromStack(GenericStack stack) {
        if (stack.what() instanceof AEFluidKey fluidKey) {
            var resource = fluidKey.toResource();
            return EntryStack.of(getIngredientType(), FluidStack.create(resource.getFluid(),
                    Math.max(1, stack.amount()) * unitsPerMb(), resource.getComponentsPatch()));
        } else {
            return null;
        }
    }

    @Nullable
    @Override
    public GenericStack getStackFromIngredient(EntryStack<FluidStack> ingredient) {
        if (ingredient.getType() == getIngredientType()) {
            FluidStack fluidStack = ingredient.castValue();
            if (fluidStack.isEmpty()) {
                return null;
            }
            return new GenericStack(toKey(fluidStack), fluidStack.getAmount() / unitsPerMb());
        }
        return null;
    }

    public static AEFluidKey toKey(FluidStack fluidStack) {
        return AEFluidKey.of(FluidResource.of(fluidStack.getFluid(), fluidStack.getPatch()));
    }
}
