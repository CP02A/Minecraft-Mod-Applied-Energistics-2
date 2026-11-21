package appeng.fabric.clientgametest.mixin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.sounds.SoundEngine;

/**
 * Client game tests only (never in the released jar): the sound engine never loads its OpenAL library, so the whole
 * run is silent. With the library unloaded every {@code play} call is a no-op (vanilla's "no sound device" path).
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Unique
    private static final Logger ae2_client_gametest$LOGGER = LoggerFactory.getLogger("ae2_client_gametest");

    @Inject(method = "loadLibrary", at = @At("HEAD"), cancellable = true)
    private void ae2_client_gametest$keepSoundOff(CallbackInfo ci) {
        ae2_client_gametest$LOGGER.info("Client game tests: sound engine kept off");
        ci.cancel();
    }
}
