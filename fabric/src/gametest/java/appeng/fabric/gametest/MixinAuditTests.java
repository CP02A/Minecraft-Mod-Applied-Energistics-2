package appeng.fabric.gametest;

import org.spongepowered.asm.mixin.MixinEnvironment;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Loads every class targeted by a (server side) mixin, so that mixins that fail to apply (missing targets, injection
 * points that match nothing) fail the run instead of crashing the first time their target is used in game.
 */
public class MixinAuditTests {

    @GameTest
    public void allServerMixinsApply(GameTestHelper helper) {
        try {
            MixinEnvironment.getCurrentEnvironment().audit();
        } catch (Throwable t) {
            var message = new StringBuilder("Mixin audit failed: ");
            for (Throwable cause = t; cause != null; cause = cause.getCause()) {
                message.append(cause).append(" <- ");
            }
            throw helper.assertionException(message.toString());
        }
        helper.succeed();
    }
}
