package appeng.fabric.mixin.hooks;

import java.util.Set;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The shim creates NeoForge's static registries (see {@code NeoForgeRegistries}) up front, but AE2 never registers
 * anything into some of them (entity data serializers). NeoForge doesn't validate its own registries, vanilla's
 * {@code BuiltInRegistries.validate} does and logs "Registry 'ae2_shim:...' was empty after loading" as an error
 * (and pauses in a debugger). Empty registries of the shim are expected, so they skip that check.
 */
@Mixin(BuiltInRegistries.class)
public class BuiltInRegistriesValidateMixin {

    @WrapOperation(method = "lambda$validate$0", at = @At(value = "INVOKE", target = "Ljava/util/Set;isEmpty()Z"))
    private static boolean ae2$allowEmptyShimRegistries(Set<?> keys, Operation<Boolean> original,
            @Local(argsOnly = true, ordinal = 1) Registry<?> registry) {
        return original.call(keys) && !"ae2_shim".equals(registry.key().identifier().getNamespace());
    }
}
