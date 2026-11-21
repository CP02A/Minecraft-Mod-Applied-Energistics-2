package appeng.fabric.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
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
 * NeoForge's {@link InputEvent.Key}, fired when {@link KeyboardHandler#keyPress} returns for key events of the game window that weren't
 * consumed by a screen (NeoForge's {@code ClientHooks.onKeyInput} at the end of the method; the returns after a screen consumed the event skip
 * it). Injected at every {@code RETURN} rather than {@code TAIL}: the compiled method returns from several branches (e.g. key releases), and
 * {@code TAIL} only covers the last one.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerKeyInputMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/gui/screens/Screen;keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z"))
    private boolean ae2$trackScreenKeyPressed(Screen screen, KeyEvent event, Operation<Boolean> original,
          @Share("consumed") LocalBooleanRef consumed) {
        boolean result = original.call(screen, event);
        consumed.set(result);
        return result;
    }

    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE",
          target = "Lnet/minecraft/client/gui/screens/Screen;keyReleased(Lnet/minecraft/client/input/KeyEvent;)Z"))
    private boolean ae2$trackScreenKeyReleased(Screen screen, KeyEvent event, Operation<Boolean> original,
          @Share("consumed") LocalBooleanRef consumed) {
        boolean result = original.call(screen, event);
        consumed.set(result);
        return result;
    }

    @Inject(method = "keyPress", at = @At("RETURN"))
    private void ae2$fireKeyInput(long handle, int action, KeyEvent event, CallbackInfo ci, @Share("consumed") LocalBooleanRef consumed) {
        if (!consumed.get() && handle != 0L && handle == minecraft.getWindow().handle()) {
            NeoForge.EVENT_BUS.post(new InputEvent.Key(event, action));
        }
    }
}
