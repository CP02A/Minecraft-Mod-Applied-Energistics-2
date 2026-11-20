package appeng.fabric.mixin.hooks;

import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import appeng.fabric.shim.RegistryAliases;

/**
 * Follows the {@link RegistryAliases} (NeoForge ids of entries the shim registers under {@code ae2_shim:}) when looking up registry
 * entries by id, like NeoForge's registry aliases ({@code MappedRegistry#resolve}).
 */
@Mixin(MappedRegistry.class)
public abstract class MappedRegistryAliasMixin<T> {

    @Shadow
    @Final
    private Map<Identifier, Holder.Reference<T>> byLocation;

    @Shadow
    public abstract ResourceKey<? extends Registry<T>> key();

    @ModifyVariable(method = "get(Lnet/minecraft/resources/Identifier;)Ljava/util/Optional;", at = @At("HEAD"), argsOnly = true)
    private Identifier ae2$resolveAlias(Identifier id) {
        if (id != null) {
            Identifier target = RegistryAliases.resolve(key(), id);
            if (target != null && !byLocation.containsKey(id)) {
                return target;
            }
        }
        return id;
    }
}
