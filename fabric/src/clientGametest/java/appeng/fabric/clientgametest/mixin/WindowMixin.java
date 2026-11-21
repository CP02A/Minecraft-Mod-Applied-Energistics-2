package appeng.fabric.clientgametest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.platform.Window;

/**
 * Client game tests only (never in the released jar): the window never confines the cursor (SDL mouse grab), so the
 * mouse can always leave it while the tests run. Fabric's client game test API already drops all real keyboard and
 * mouse events and cancels the relative-mode grab and cursor warps.
 */
@Mixin(Window.class)
public abstract class WindowMixin {
    @Inject(method = "updateWindowMouseGrab", at = @At("HEAD"), cancellable = true)
    private void ae2_client_gametest$neverGrabMouse(CallbackInfo ci) {
        ci.cancel();
    }
}
