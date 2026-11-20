package appeng.fabric.mixin.client;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import appeng.shim.neoforged.neoforge.client.event.InputEvent;
import appeng.shim.neoforged.neoforge.common.NeoForge;

/**
 * NeoForge's {@link InputEvent.Key}, fired at the end of {@link KeyboardHandler#keyPress} for key events of the game window that weren't
 * consumed by a screen (NeoForge's {@code ClientHooks.onKeyInput}; the early returns for consumed events skip the {@code TAIL}
 * injection like they skip NeoForge's call).
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerKeyInputMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("TAIL"))
    private void ae2$fireKeyInput(long handle, int action, KeyEvent event, CallbackInfo ci) {
        if (handle != 0L && handle == minecraft.getWindow().handle()) {
            NeoForge.EVENT_BUS.post(new InputEvent.Key(event, action));
        }
    }
}
