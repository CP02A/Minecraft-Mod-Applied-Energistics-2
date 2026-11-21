package appeng.client.integrations.jei;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

import mezz.jei.api.fabric.constants.FabricTypes;
import mezz.jei.api.fabric.ingredients.fluids.IJeiFluidIngredient;
import mezz.jei.api.fabric.ingredients.fluids.JeiFluidIngredient;
import mezz.jei.api.ingredients.IIngredientType;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import appeng.client.api.integrations.jei.IngredientConverter;
import appeng.fabric.shim.transfer.ResourceConversion;

/**
 * Fabric version of AE2's {@code FluidIngredientConverter} (excluded from the source sync, see fabric/build.gradle): JEI's
 * fluid ingredient on Fabric is {@link FabricTypes#FLUID_STACK} ({@link FluidVariant} + droplets) instead of NeoForge's
 * FluidStack (millibuckets). AE2's fluid amounts are millibuckets on both loaders.
 */
public class FluidIngredientConverter implements IngredientConverter<IJeiFluidIngredient> {
    private static final long DROPLETS_PER_MB = FluidConstants.BUCKET / AEFluidKey.AMOUNT_BUCKET;

    @Override
    public IIngredientType<IJeiFluidIngredient> getIngredientType() {
        return FabricTypes.FLUID_STACK;
    }

    @Nullable
    @Override
    public IJeiFluidIngredient getIngredientFromStack(GenericStack stack) {
        if (stack.what() instanceof AEFluidKey fluidKey) {
            var variant = ResourceConversion.FLUID.toVariant(fluidKey.toResource());
            return new JeiFluidIngredient(variant, Math.max(1, stack.amount()) * DROPLETS_PER_MB);
        } else {
            return null;
        }
    }

    @Nullable
    @Override
    public GenericStack getStackFromIngredient(IJeiFluidIngredient ingredient) {
        var variant = ingredient.getFluidVariant();
        if (variant.isBlank()) {
            return null;
        }
        var key = AEFluidKey.of(ResourceConversion.FLUID.toResource(variant));
        return new GenericStack(key, ingredient.getAmount() / DROPLETS_PER_MB);
    }
}
