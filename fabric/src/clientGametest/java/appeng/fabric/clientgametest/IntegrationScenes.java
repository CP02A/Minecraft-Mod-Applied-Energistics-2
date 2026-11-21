package appeng.fabric.clientgametest;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/**
 * Scenes of the optional integrations (docs/fabric-port.md, "Integrations"). They only run when the mod is loaded
 * ({@code ./gradlew :fabric:runClientGametest -PwithIntegrations}) and are skipped otherwise, so the default run
 * doesn't need the mods. Code using a mod's API lives in a nested class that is only loaded when the mod is present.
 */
final class IntegrationScenes {
    private IntegrationScenes() {
    }

    /**
     * JEI's recipe view of AE2's inscriber category (AE2's JEI plugin: categories, recipes synced from the server,
     * drawables).
     */
    static void jeiInscriber(Shots shots) {
        if (!FabricLoader.getInstance().isModLoaded("jei")) {
            shots.check("jei_inscriber", true, "skipped, JEI is not loaded (-PwithIntegrations)");
            return;
        }
        shots.reset();
        shots.camera(0.5, 1.6, -1.5, 0, 0);
        Jei.showInscriberRecipes(shots);
        shots.context().waitFor(mc -> mc.gui.screen() != null
                && mc.gui.screen().getClass().getName().startsWith("mezz.jei"));
        shots.context().getInput().setCursorPos(0, 0);
        shots.context().waitTicks(20);
        shots.screenshot("jei_inscriber");
        shots.runOnClient(mc -> mc.gui.setScreen(null));
        shots.context().waitTicks(5);
    }

    /**
     * Jade's tooltip on an ME drive and an ME controller (AE2's Jade plugin: server data, body providers).
     */
    static void jadeTooltips(Shots shots) {
        if (!FabricLoader.getInstance().isModLoaded("jade")) {
            shots.check("jade", true, "skipped, Jade is not loaded (-PwithIntegrations)");
            return;
        }
        shots.reset();
        shots.buildPlot(BlockPos.ZERO, plot -> {
            // The controller (animated lights) sits behind the drive, out of the drive shot
            plot.creativeEnergyCell("0 0 4");
            plot.block("0 1 4", AEBlocks.CONTROLLER);
            plot.blockEntity("0 1 3", AEBlocks.DRIVE, drive -> {
                var cell = AEItems.ITEM_CELL_4K.stack();
                var inv = appeng.api.storage.StorageCells.getCellInventory(cell, null);
                inv.insert(AEItemKey.of(Items.DIAMOND), 64, appeng.api.config.Actionable.MODULATE,
                        new appeng.me.helpers.BaseActionSource());
                drive.getInternalInventory().addItems(cell);
            });
        });
        shots.context().waitTicks(40);
        shots.hud(true);
        try {
            // Looking at the drive from the south side, then at the controller from the north side (eye height 1.5 =
            // the middle of the blocks)
            shots.camera(0.5, 1.5, 0.5, 0, 0);
            shots.context().waitTicks(20);
            shots.screenshot("jade_drive");
            shots.camera(0.5, 1.5, 6.5, 180, 0);
            shots.context().waitTicks(20);
            // The controller's lights are animated: only the blank frame and missing texture checks
            shots.screenshot("jade_controller", false);
        } finally {
            shots.hud(false);
        }
    }

    private static final class Jei {
        static void showInscriberRecipes(Shots shots) {
            shots.context().waitFor(mc -> appeng.client.integrations.jei.JEIPlugin.instance() != null);
            shots.runOnClient(mc -> appeng.client.integrations.jei.JEIPlugin.instance().getRecipesGui()
                    .showTypes(java.util.List.of(mezz.jei.api.recipe.types.IRecipeType
                            .create(appeng.recipes.AERecipeTypes.INSCRIBER))));
        }
    }
}
