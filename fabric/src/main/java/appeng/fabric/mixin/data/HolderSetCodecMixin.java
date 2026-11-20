package appeng.fabric.mixin.data;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.codec.HolderSetCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import appeng.shim.neoforged.neoforge.registries.NeoForgeRegistries;
import appeng.shim.neoforged.neoforge.registries.holdersets.ICustomHolderSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds support for NeoForge's custom holder sets ({@code {"type": "neoforge:or", ...}}) to vanilla's holder set codec, like NeoForge does.
 */
@Mixin(HolderSetCodec.class)
public abstract class HolderSetCodecMixin<E> {

    @Shadow
    @Final
    private ResourceKey<? extends Registry<E>> registryKey;

    @Unique
    private Codec<ICustomHolderSet<E>> ae2$customCodec;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2$createCustomCodec(ResourceKey<? extends Registry<E>> registryKey, Codec<Holder<E>> holderCodec, boolean forceList, CallbackInfo ci) {
        //Note: Lazily initialized, as holder set codecs are created during bootstrap before the shim's registries exist
        this.ae2$customCodec = Codec.lazyInitialized(() -> NeoForgeRegistries.HOLDER_SET_TYPES.byNameCodec()
              .dispatch(ICustomHolderSet::type, type -> type.makeCodec(registryKey, holderCodec, forceList)));
    }

    @Inject(method = "decode", at = @At("HEAD"), cancellable = true)
    private <T> void ae2$decodeCustom(DynamicOps<T> ops, T input, CallbackInfoReturnable<DataResult<Pair<HolderSet<E>, T>>> cir) {
        DataResult<MapLike<T>> map = ops.getMap(input);
        if (map.isSuccess()) {
            T type = map.getOrThrow().get("type");
            //Only handle objects whose type is a registered custom holder set type. Vanilla's codec also accepts inline objects for inlineable
            // registries (for example an inline loot table with "type": "minecraft:chest"), which must keep going through vanilla's logic
            if (type != null && Identifier.CODEC.parse(ops, type).result().filter(NeoForgeRegistries.HOLDER_SET_TYPES::containsKey).isPresent()) {
                cir.setReturnValue(ae2$customCodec.decode(ops, input).map(pair -> pair.mapFirst(set -> set)));
            }
        }
    }

    @Inject(method = "encode(Lnet/minecraft/core/HolderSet;Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;", at = @At("HEAD"),
          cancellable = true)
    private <T> void ae2$encodeCustom(HolderSet<E> input, DynamicOps<T> ops, T prefix, CallbackInfoReturnable<DataResult<T>> cir) {
        if (input instanceof ICustomHolderSet<E> custom) {
            cir.setReturnValue(ae2$customCodec.encode(custom, ops, prefix));
        }
    }
}
