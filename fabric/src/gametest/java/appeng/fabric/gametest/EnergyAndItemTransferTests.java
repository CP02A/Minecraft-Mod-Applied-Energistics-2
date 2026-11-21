package appeng.fabric.gametest;

import static appeng.fabric.gametest.TestSupport.buildPlot;
import static appeng.fabric.gametest.TestSupport.check;
import static appeng.fabric.gametest.TestSupport.checkEquals;
import static appeng.fabric.gametest.TestSupport.energy;

import java.util.function.Consumer;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;

import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyItem;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.config.Actionable;
import appeng.api.config.PowerUnit;
import appeng.api.features.P2PTunnelAttunement;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKeyType;
import appeng.blockentity.misc.ChargerBlockEntity;
import appeng.blockentity.powersink.AEBasePoweredBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.server.testplots.P2PPlotHelper;
import appeng.server.testworld.PlotBuilder;
import appeng.server.testworld.PlotTestHelper;
import appeng.util.Platform;

/**
 * Energy and item rows of the transfer test matrix (docs/fabric-port-gaps.md, T11-T17): Team Reborn Energy on AE2
 * blocks, parts and items, and AE2 using Fabric fluid/energy items.
 */
public class EnergyAndItemTransferTests {
    private static final BlockPos O = BlockPos.ZERO;

    // T11: FE P2P between Team Reborn storages
    @GameTest(maxTicks = 200)
    public void t11EnergyP2PBetweenTeamRebornStorages(GameTestHelper gameTest) {
        var outputTarget = new BlockPos(2, 0, 0);
        var input = new BlockPos(-1, 0, 0);
        var helper = buildPlot(gameTest, plot -> P2PPlotHelper.placeTunnel(plot, AEParts.FE_P2P_TUNNEL));
        TestSupport.placeTestBlock(helper, outputTarget, TestContent.ENERGY);
        var target = TestContent.energy(helper.getLevel(), helper.absolutePos(outputTarget));
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                .thenIdle(5)
                .thenExecute(() -> {
                    check(helper, EnergyStorage.SIDED.find(helper.getLevel(), helper.absolutePos(input),
                            Direction.UP) == null, "no energy storage on the tunnel's cable bus where there is no part");
                    var storage = energy(helper, input, Direction.WEST);
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 1000L, storage.insert(1000, tx), "inserted (aborted)");
                    }
                    checkEquals(helper, 0L, target.amount, "energy after the aborted transaction");
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 1000L, storage.insert(1000, tx), "inserted");
                        tx.commit();
                    }
                    checkEquals(helper, 1000L, target.amount, "energy that passed the tunnel");
                })
                .thenSucceed();
    }

    // T12/T13: Team Reborn energy into AE2's energy acceptors and controller (stored in the grid)
    @GameTest(maxTicks = 200)
    public void t12EnergyAcceptorBlock(GameTestHelper gameTest) {
        gridAcceptsEnergy(gameTest, plot -> plot.block(O, AEBlocks.ENERGY_ACCEPTOR), Direction.UP);
    }

    @GameTest(maxTicks = 200)
    public void t12EnergyAcceptorPart(GameTestHelper gameTest) {
        gridAcceptsEnergy(gameTest, plot -> plot.cable(O).part(Direction.DOWN, AEParts.ENERGY_ACCEPTOR),
                Direction.DOWN);
    }

    // A single burst of energy into the controller of an unpowered grid doesn't show up in the grid (also through
    // AE2's own capability and transaction, without the Fabric bridge), so feed it continuously like AE2's fe_controller
    // test plot does
    @GameTest(maxTicks = 200)
    public void t12Controller(GameTestHelper gameTest) {
        var helper = buildPlot(gameTest, plot -> {
            plot.block(O, AEBlocks.CONTROLLER);
            plot.block(new BlockPos(1, 0, 0), AEBlocks.ENERGY_CELL);
        });
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                .thenWaitUntil(() -> {
                    var storage = energy(helper, O, Direction.UP);
                    try (var tx = Transaction.openOuter()) {
                        storage.insert(1000, tx);
                        tx.commit();
                    }
                    var power = helper.getGrid(O).getEnergyService().getStoredPower();
                    check(helper, power > 0, "grid power " + power);
                })
                .thenExecute(() -> {
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 0L, energy(helper, O, Direction.UP).extract(1000, tx),
                                "extracted energy");
                    }
                })
                .thenSucceed();
    }

    private static void gridAcceptsEnergy(GameTestHelper gameTest, Consumer<PlotBuilder> setup, Direction side) {
        var helper = buildPlot(gameTest, plot -> {
            setup.accept(plot);
            plot.block(new BlockPos(1, 0, 0), AEBlocks.ENERGY_CELL);
        });
        var before = new double[1];
        var expected = PowerUnit.FE.convertTo(PowerUnit.AE, 1000);
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                // A grid with a controller boots (channel assignment) before it uses power
                .thenWaitUntil(() -> check(helper, !helper.getGrid(O).getPathingService().isNetworkBooting(),
                        "grid booted"))
                .thenIdle(5)
                .thenExecute(() -> {
                    var storage = energy(helper, O, side);
                    before[0] = helper.getGrid(O).getEnergyService().getStoredPower();
                    long inserted;
                    try (var tx = Transaction.openOuter()) {
                        inserted = storage.insert(1000, tx);
                        tx.commit();
                    }
                    checkEquals(helper, 1000L, inserted, "inserted energy");
                })
                // Acceptors buffer the energy and hand it to the grid on their next tick; allow for idle drain
                .thenWaitUntil(() -> {
                    var gained = helper.getGrid(O).getEnergyService().getStoredPower() - before[0];
                    check(helper, gained >= expected * 0.9 && gained <= expected + 1,
                            "grid gained " + gained + " AE, expected " + expected);
                })
                .thenExecute(() -> {
                    var storage = energy(helper, O, side);
                    try (var tx = Transaction.openOuter()) {
                        var huge = storage.insert(Long.MAX_VALUE, tx);
                        check(helper, huge >= 0 && huge <= Integer.MAX_VALUE,
                                "insert(Long.MAX_VALUE) must not overflow, was " + huge);
                    }
                    // T13: AE2 never exports power
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 0L, storage.extract(1000, tx), "extracted energy");
                    }
                })
                .thenSucceed();
    }

    // T12: machines with an internal buffer (inscriber, charger, growth accelerator)
    @GameTest(maxTicks = 100)
    public void t12PoweredMachines(GameTestHelper gameTest) {
        var inscriber = new BlockPos(-2, 0, 0);
        var charger = new BlockPos(0, 0, 0);
        var accelerator = new BlockPos(2, 0, 0);
        var helper = buildPlot(gameTest, plot -> {
            plot.block(inscriber, AEBlocks.INSCRIBER);
            plot.block(charger, AEBlocks.CHARGER);
            plot.block(accelerator, AEBlocks.GROWTH_ACCELERATOR);
        });
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                .thenExecute(() -> {
                    for (var pos : new BlockPos[] { inscriber, charger, accelerator }) {
                        machineAcceptsEnergy(helper, pos);
                    }
                })
                .thenSucceed();
    }

    private static void machineAcceptsEnergy(PlotTestHelper helper, BlockPos pos) {
        long inserted = 0;
        for (var side : Direction.values()) {
            var storage = EnergyStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), side);
            if (storage != null) {
                try (var tx = Transaction.openOuter()) {
                    inserted += storage.insert(100, tx);
                    tx.commit();
                }
            }
        }
        check(helper, inserted > 0, "no energy inserted into " + helper.getLevel().getBlockState(
                helper.absolutePos(pos)));
        var be = helper.getBlockEntity(pos, AEBasePoweredBlockEntity.class);
        check(helper, be.getInternalCurrentPower() > 0, "no power stored in " + be);
    }

    // T14: Fabric charges an AE2 item in a player slot
    @GameTest
    public void t14FabricChargesAe2ItemInPlayerSlot(GameTestHelper gameTest) {
        var level = gameTest.getLevel();
        var player = Platform.getFakePlayer(level, null);
        var inventory = player.getInventory();
        int slot = 8;
        inventory.setItem(slot, AEItems.WIRELESS_TERMINAL.stack());
        try {
            var context = ContainerItemContext.ofPlayerSlot(player, PlayerInventoryStorage.of(player).getSlot(slot));
            var storage = context.find(EnergyStorage.ITEM);
            gameTest.assertTrue(storage != null, net.minecraft.network.chat.Component
                    .literal("No Team Reborn energy storage for the wireless terminal"));
            var item = (IAEItemPowerStorage) AEItems.WIRELESS_TERMINAL.asItem();
            try (var tx = Transaction.openOuter()) {
                gameTest.assertTrue(storage.insert(1000, tx) > 0, net.minecraft.network.chat.Component
                        .literal("energy inserted (aborted)"));
            }
            gameTest.assertValueEqual(item.getAECurrentPower(inventory.getItem(slot)), 0.0,
                    "power after the aborted transaction");
            long inserted;
            try (var tx = Transaction.openOuter()) {
                inserted = storage.insert(1000, tx);
                tx.commit();
            }
            gameTest.assertValueEqual(inserted, 1000L, "inserted energy");
            gameTest.assertValueEqual(item.getAECurrentPower(inventory.getItem(slot)),
                    PowerUnit.FE.convertTo(PowerUnit.AE, 1000), "AE stored in the terminal in the player slot");
        } finally {
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        gameTest.succeed();
    }

    // T15: the charger doesn't charge Fabric energy items
    @GameTest(maxTicks = 200)
    public void t15ChargerIgnoresFabricEnergyItems(GameTestHelper gameTest) {
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(0, -1, 0));
            plot.block(O, AEBlocks.CHARGER);
        });
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                .thenExecute(() -> helper.getBlockEntity(O, ChargerBlockEntity.class).getInternalInventory()
                        .setItemDirect(0, new ItemStack(TestContent.BATTERY)))
                .thenIdle(40)
                .thenExecute(() -> {
                    var stack = helper.getBlockEntity(O, ChargerBlockEntity.class).getInternalInventory()
                            .getStackInSlot(0);
                    check(helper, stack.is(TestContent.BATTERY), "battery still in the charger, was " + stack);
                    checkEquals(helper, 0L, SimpleEnergyItem.getStoredEnergyUnchecked(stack), "battery energy");
                })
                .thenSucceed();
    }

    // T16: AE2 fills and drains a Fabric fluid container item in a player's inventory; water bottles don't move
    @GameTest
    public void t16Ae2FillsAndDrainsFabricFluidItem(GameTestHelper gameTest) {
        var player = Platform.getFakePlayer(gameTest.getLevel(), null);
        var inventory = player.getInventory();
        int slot = 7;
        var water = AEFluidKey.of(Fluids.WATER);
        try {
            inventory.setItem(slot, new ItemStack(TestContent.EMPTY_CELL));
            var context = ContainerItemStrategies.findOwnedItemContext(AEKeyType.fluids(), player,
                    inventory.getItem(slot));
            gameTest.assertTrue(context != null, net.minecraft.network.chat.Component.literal("no context (empty)"));
            gameTest.assertValueEqual(context.insert(water, 1000, Actionable.SIMULATE), 1000L, "simulated fill");
            gameTest.assertTrue(inventory.getItem(slot).is(TestContent.EMPTY_CELL),
                    net.minecraft.network.chat.Component.literal("simulation must not change the item"));
            gameTest.assertValueEqual(context.insert(water, 1000, Actionable.MODULATE), 1000L, "fill");
            gameTest.assertTrue(inventory.getItem(slot).is(TestContent.WATER_CELL),
                    net.minecraft.network.chat.Component.literal("filled cell in the slot, was "
                            + inventory.getItem(slot)));

            context = ContainerItemStrategies.findOwnedItemContext(AEKeyType.fluids(), player,
                    inventory.getItem(slot));
            gameTest.assertTrue(context != null, net.minecraft.network.chat.Component.literal("no context (full)"));
            var content = context.getExtractableContent();
            gameTest.assertTrue(content != null && content.what().equals(water) && content.amount() == 1000,
                    net.minecraft.network.chat.Component.literal("extractable content: " + content));
            gameTest.assertValueEqual(context.extract(water, 1000, Actionable.MODULATE), 1000L, "drain");
            gameTest.assertTrue(inventory.getItem(slot).is(TestContent.EMPTY_CELL),
                    net.minecraft.network.chat.Component.literal("empty cell in the slot, was "
                            + inventory.getItem(slot)));

            // 27000 droplets aren't whole mB: nothing moves, nothing is lost
            inventory.setItem(slot, PotionContents.createItemStack(Items.POTION, Potions.WATER));
            context = ContainerItemStrategies.findOwnedItemContext(AEKeyType.fluids(), player,
                    inventory.getItem(slot));
            if (context != null) {
                gameTest.assertValueEqual(context.extract(water, 1000, Actionable.MODULATE), 0L, "water bottle");
            }
            gameTest.assertTrue(inventory.getItem(slot).is(Items.POTION),
                    net.minecraft.network.chat.Component.literal("water bottle kept, was " + inventory.getItem(slot)));
        } finally {
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        gameTest.succeed();
    }

    // T17: P2P attunement with Fabric fluid and energy items
    @GameTest
    public void t17P2PAttunementWithFabricItems(GameTestHelper gameTest) {
        var fluidTunnel = P2PTunnelAttunement.getTunnelPartByTriggerItem(new ItemStack(TestContent.EMPTY_CELL));
        gameTest.assertTrue(fluidTunnel.is(AEParts.FLUID_P2P_TUNNEL.asItem()),
                net.minecraft.network.chat.Component.literal("fluid container attunes to " + fluidTunnel));
        var energyTunnel = P2PTunnelAttunement.getTunnelPartByTriggerItem(new ItemStack(TestContent.BATTERY));
        gameTest.assertTrue(energyTunnel.is(AEParts.FE_P2P_TUNNEL.asItem()),
                net.minecraft.network.chat.Component.literal("energy item attunes to " + energyTunnel));
        gameTest.succeed();
    }
}
