package appeng.fabric.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

import appeng.core.AppEng;
import appeng.core.definitions.AEBlocks;

/**
 * Basic checks that AE2 is constructed through the shim on a dedicated (game test) server.
 */
public class SmokeTests {

    @GameTest
    public void ae2IsConstructed(GameTestHelper helper) {
        helper.assertTrue(AppEng.instance() != null, Component.literal("AppEng.instance() is set"));
        helper.assertValueEqual(BuiltInRegistries.BLOCK.getKey(AEBlocks.CONTROLLER.block()), AppEng.makeId("controller"),
                "controller block id");
        helper.succeed();
    }

    @GameTest
    public void ae2TestPlotsAreRegistered(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.TEST_INSTANCE);
        var count = registry.listElementIds().filter(key -> key.identifier().getNamespace().equals(AppEng.MOD_ID)).count();
        helper.assertTrue(count > 50, Component.literal("AE2's test plots are registered (appeng.tests), found " + count));
        helper.succeed();
    }
}
