package appeng.fabric.mixin.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.math.Transformation;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.Map;
import appeng.fabric.shim.client.ModelPropertiesBridge;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.util.context.ContextMap;
import appeng.shim.neoforged.neoforge.client.model.ExtraFaceData;
import appeng.shim.neoforged.neoforge.client.model.NeoForgeModelProperties;
import appeng.shim.neoforged.neoforge.common.util.TransformationHelper;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge's root transform, part visibility and item layer face data properties of json models (read by {@link CuboidModelDeserializerMixin}), and
 * NeoForge's {@link Transformation} deserializer in {@link CuboidModel#GSON}.
 */
@Mixin(CuboidModel.class)
public abstract class CuboidModelMixin implements ModelPropertiesBridge.CuboidModelProperties {

    @Unique
    @Nullable
    private Transformation ae2$rootTransform;
    @Unique
    private Map<String, Boolean> ae2$partVisibility = Map.of();
    @Unique
    private Int2ObjectMap<ExtraFaceData> ae2$itemLayerFaceData = Int2ObjectMaps.emptyMap();

    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE", target = "Lcom/google/gson/GsonBuilder;create()Lcom/google/gson/Gson;"))
    private static Gson ae2$addTransformationDeserializer(GsonBuilder builder, Operation<Gson> original) {
        return original.call(builder.registerTypeAdapter(Transformation.class, new TransformationHelper.Deserializer()));
    }

    @Override
    public void ae2$setNeoForgeProperties(@Nullable Transformation rootTransform, Map<String, Boolean> partVisibility,
          Int2ObjectMap<ExtraFaceData> itemLayerFaceData) {
        this.ae2$rootTransform = rootTransform;
        this.ae2$partVisibility = partVisibility;
        this.ae2$itemLayerFaceData = itemLayerFaceData;
    }

    /**
     * Overrides {@link appeng.shim.neoforged.neoforge.client.extensions.UnbakedModelExtension#fillAdditionalProperties(ContextMap.Builder)}.
     */
    public void fillAdditionalProperties(ContextMap.Builder propertiesBuilder) {
        NeoForgeModelProperties.fillRootTransformProperty(propertiesBuilder, ae2$rootTransform);
        //Note: The fields can be null for models that weren't created by the json deserializer (such as the missing model)
        if (ae2$partVisibility != null) {
            NeoForgeModelProperties.fillPartVisibilityProperty(propertiesBuilder, ae2$partVisibility);
        }
        if (ae2$itemLayerFaceData != null) {
            NeoForgeModelProperties.fillItemLayerFaceData(propertiesBuilder, ae2$itemLayerFaceData);
        }
    }
}
