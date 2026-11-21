package appeng.fabric.gametest;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import team.reborn.energy.api.EnergyStorage;

import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.server.testworld.Plot;
import appeng.server.testworld.PlotBuilder;
import appeng.server.testworld.PlotTestHelper;
import appeng.util.Platform;

/**
 * Builds AE2 test plots ({@link Plot}, the same builder AE2's own test plots use) inside the 8x8x8 structure of a
 * Fabric game test, and finds the Fabric APIs of blocks.
 */
final class TestSupport {
    /**
     * Where the plot origin (0, 0, 0) is in the test structure, so plots can use -3..4 on each axis.
     */
    static final BlockPos ORIGIN = new BlockPos(3, 1, 3);

    private TestSupport() {
    }

    static PlotTestHelper buildPlot(GameTestHelper helper, Consumer<PlotBuilder> setup) {
        var plot = new Plot(Identifier.fromNamespaceAndPath(TestContent.MOD_ID, "plot"));
        setup.accept(plot);
        var level = helper.getLevel();
        plot.build(level, Platform.getFakePlayer(level, null), helper.absolutePos(ORIGIN));
        return new PlotTestHelper(ORIGIN, helper.testInfo);
    }

    /**
     * Places one of the {@link TestContent} blocks with fresh storage.
     */
    static void placeTestBlock(PlotTestHelper helper, BlockPos pos, Block block) {
        TestContent.reset(helper.getLevel(), helper.absolutePos(pos));
        helper.setBlock(pos, block);
    }

    static Storage<ItemVariant> items(PlotTestHelper helper, BlockPos pos, @Nullable Direction side) {
        var storage = ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), side);
        if (storage == null) {
            throw helper.assertionException("No Fabric item storage at " + pos + " (side " + side + ")");
        }
        return storage;
    }

    static Storage<FluidVariant> fluids(PlotTestHelper helper, BlockPos pos, @Nullable Direction side) {
        var storage = FluidStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), side);
        if (storage == null) {
            throw helper.assertionException("No Fabric fluid storage at " + pos + " (side " + side + ")");
        }
        return storage;
    }

    static EnergyStorage energy(PlotTestHelper helper, BlockPos pos, @Nullable Direction side) {
        var storage = EnergyStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), side);
        if (storage == null) {
            throw helper.assertionException("No Team Reborn energy storage at " + pos + " (side " + side + ")");
        }
        return storage;
    }

    static MEStorage network(PlotTestHelper helper, BlockPos gridPos) {
        return helper.getGrid(gridPos).getStorageService().getInventory();
    }

    static long networkAmount(PlotTestHelper helper, BlockPos gridPos, AEKey key) {
        return network(helper, gridPos).getAvailableStacks().get(key);
    }

    static IActionSource source() {
        return IActionSource.empty();
    }

    static void check(PlotTestHelper helper, boolean condition, String message) {
        if (!condition) {
            throw helper.assertionException(message);
        }
    }

    static void checkEquals(PlotTestHelper helper, Object expected, Object actual, String what) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw helper.assertionException(what + ": expected " + expected + ", got " + actual);
        }
    }
}
