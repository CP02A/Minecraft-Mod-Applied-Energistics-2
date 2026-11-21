package appeng.fabric.mixin.client;

import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import org.spongepowered.asm.mixin.Mixin;

/**
 * The shim's {@code UnbakedModelExtension} makes {@link net.minecraft.client.resources.model.UnbakedModel} a {@link ResolvableModel} with an empty
 * default {@code resolveDependencies}, like NeoForge. That method overrides vanilla's, so it can't be prefixed, and the NeoForge shims of other ports
 * (e.g. Mekanism's) inject the same default: on vanilla's unbaked models, calling it would throw an {@link IncompatibleClassChangeError}. Implementing it
 * in the classes (empty, like every shim's default) resolves that. Listed in {@code ALLOWED_MEMBERS} of {@code check_injected_interfaces.py}.
 */
@Mixin({ CuboidModel.class, ItemModelGenerator.class })
public abstract class UnbakedModelResolveDependenciesMixin implements ResolvableModel {

    @Override
    public void resolveDependencies(ResolvableModel.Resolver resolver) {
    }
}
