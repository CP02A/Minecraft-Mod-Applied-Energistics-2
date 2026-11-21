package appeng.fabric.gametest;

import static appeng.fabric.gametest.TestSupport.buildPlot;
import static appeng.fabric.gametest.TestSupport.check;
import static appeng.fabric.gametest.TestSupport.checkEquals;

import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.AECapabilities;
import appeng.api.config.Settings;
import appeng.api.config.YesNo;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.server.testworld.PlotTestHelper;

/**
 * T18 (pattern provider pushing into a Fabric machine) and T19 (AE2's own, shim-only block capabilities between AE2
 * blocks) of the transfer test matrix.
 */
public class Ae2CapabilityTests {
    private static final BlockPos O = BlockPos.ZERO;

    // T18: pattern provider pushing into a Fabric inventory, blocking mode on
    @GameTest(maxTicks = 200)
    public void t18PatternProviderPushesIntoFabricInventory(GameTestHelper gameTest) {
        var machinePos = new BlockPos(0, 1, 0);
        var pattern = PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(AEItemKey.of(Blocks.OAK_LOG), 1)),
                List.of(new GenericStack(AEItemKey.of(Blocks.OAK_PLANKS), 4)));
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(0, -1, 0));
            plot.blockEntity(O, AEBlocks.PATTERN_PROVIDER, pp -> {
                pp.getLogic().getConfigManager().putSetting(Settings.BLOCKING_MODE, YesNo.YES);
                pp.getLogic().getPatternInv().addItems(pattern.copy());
            });
        });
        TestSupport.placeTestBlock(helper, machinePos, TestContent.INVENTORY);
        var machine = TestContent.inventory(helper.getLevel(), helper.absolutePos(machinePos));
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                // The provider only pushes once its grid node is active (powered)
                .thenWaitUntil(() -> check(helper, push(helper, pattern), "first push"))
                .thenExecute(() -> {
                    checkEquals(helper, 1, machine.countItem(Items.OAK_LOG), "logs pushed into the machine");
                    check(helper, !push(helper, pattern), "blocking mode: the machine still holds the inputs");
                    machine.clearContent();
                    check(helper, push(helper, pattern), "push after the machine was emptied");
                    checkEquals(helper, 1, machine.countItem(Items.OAK_LOG), "logs pushed into the machine");
                })
                .thenSucceed();
    }

    private static boolean push(PlotTestHelper helper, net.minecraft.world.item.ItemStack pattern) {
        var details = PatternDetailsHelper.decodePattern(pattern, (ServerLevel) helper.getLevel());
        var inputs = new KeyCounter[] { new KeyCounter() };
        inputs[0].add(AEItemKey.of(Blocks.OAK_LOG), 1);
        return helper.getBlockEntity(O, PatternProviderBlockEntity.class).getLogic().pushPattern(details, inputs);
    }

    // T19: AE2's own capabilities resolve between AE2 blocks (they are not bridged to Fabric lookups)
    @GameTest(maxTicks = 100)
    public void t19Ae2OwnCapabilitiesResolve(GameTestHelper gameTest) {
        var charger = new BlockPos(-2, 0, 0);
        var iface = new BlockPos(0, 0, 0);
        var assembler = new BlockPos(2, 0, 0);
        var cable = new BlockPos(0, 0, 2);
        var helper = buildPlot(gameTest, plot -> {
            plot.block(charger, AEBlocks.CHARGER);
            plot.block(iface, AEBlocks.INTERFACE);
            plot.block(assembler, AEBlocks.MOLECULAR_ASSEMBLER);
            plot.cable(cable);
        });
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                .thenExecute(() -> {
                    check(helper, anySide(helper, charger, AECapabilities.CRANKABLE), "CRANKABLE on the charger");
                    check(helper, anySide(helper, iface, AECapabilities.ME_STORAGE), "ME_STORAGE on the interface");
                    check(helper, anySide(helper, iface, AECapabilities.GENERIC_INTERNAL_INV),
                            "GENERIC_INTERNAL_INV on the interface");
                    check(helper, anySide(helper, assembler, AECapabilities.CRAFTING_MACHINE),
                            "CRAFTING_MACHINE on the molecular assembler");
                    check(helper, helper.getCapability(cable, AECapabilities.IN_WORLD_GRID_NODE_HOST, null) != null,
                            "IN_WORLD_GRID_NODE_HOST on the cable");
                })
                .thenSucceed();
    }

    private static <T> boolean anySide(PlotTestHelper helper, BlockPos pos,
            appeng.shim.neoforged.neoforge.capabilities.BlockCapability<T, Direction> capability) {
        for (var side : Direction.values()) {
            if (helper.getCapability(pos, capability, side) != null) {
                return true;
            }
        }
        return false;
    }
}
