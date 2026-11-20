package appeng.fabric.mixin.hooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.MinecraftServer;
import appeng.shim.neoforged.fml.util.thread.SidedThreadGroups;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Starts the server thread in {@link SidedThreadGroups#SERVER}, like NeoForge's patch of {@code MinecraftServer.spin}. Code written against NeoForge
 * (AE2's {@code Platform.isServer()}/{@code assertServerThread()}) identifies the server thread by its thread group.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerThreadGroupMixin {

    @WrapOperation(method = "spin", at = @At(value = "NEW", target = "(Ljava/lang/Runnable;Ljava/lang/String;)Ljava/lang/Thread;"))
    private static Thread ae2$serverThreadGroup(Runnable runnable, String name, Operation<Thread> original) {
        return new Thread(SidedThreadGroups.SERVER, runnable, name);
    }
}
