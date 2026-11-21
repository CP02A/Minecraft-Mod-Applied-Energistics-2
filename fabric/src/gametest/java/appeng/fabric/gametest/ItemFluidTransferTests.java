package appeng.fabric.gametest;

import static appeng.fabric.gametest.TestSupport.buildPlot;
import static appeng.fabric.gametest.TestSupport.check;
import static appeng.fabric.gametest.TestSupport.checkEquals;
import static appeng.fabric.gametest.TestSupport.fluids;
import static appeng.fabric.gametest.TestSupport.items;
import static appeng.fabric.gametest.TestSupport.network;
import static appeng.fabric.gametest.TestSupport.networkAmount;
import static appeng.fabric.gametest.TestSupport.source;

import java.util.function.Supplier;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.config.Settings;
import appeng.api.config.StorageFilter;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.helpers.externalstorage.GenericStackInv;
import appeng.parts.misc.InterfacePart;
import appeng.parts.storagebus.StorageBusPart;
import appeng.server.testplots.P2PPlotHelper;

/**
 * Item and fluid rows of the transfer test matrix (docs/fabric-port-gaps.md, T1-T10, T20): AE2 blocks and parts used
 * through the Fabric Transfer API, and AE2 using Fabric storages (test blocks of {@link TestContent}, vanilla blocks
 * that only Fabric exposes) through the shim's capability bridge.
 */
public class ItemFluidTransferTests {
    private static final BlockPos O = BlockPos.ZERO;

    // Keys can only be created once the registries' components are bound (not while the test classes are loaded)
    private static AEItemKey iron() {
        return AEItemKey.of(Items.IRON_INGOT);
    }

    private static AEFluidKey water() {
        return AEFluidKey.of(Fluids.WATER);
    }

    private static long total(GenericStackInv inv, AEKey key) {
        long total = 0;
        for (int i = 0; i < inv.size(); i++) {
            if (key.equals(inv.getKey(i))) {
                total += inv.getAmount(i);
            }
        }
        return total;
    }

    // T1: Fabric extracts the items an ME interface stocks
    @GameTest(maxTicks = 200)
    public void t1InterfaceBlockStockFabricExtract(GameTestHelper gameTest) {
        interfaceStockFabricExtract(gameTest, false);
    }

    @GameTest(maxTicks = 200)
    public void t1InterfacePartStockFabricExtract(GameTestHelper gameTest) {
        interfaceStockFabricExtract(gameTest, true);
    }

    private static void interfaceStockFabricExtract(GameTestHelper gameTest, boolean part) {
        var stock = new GenericStack(iron(), 64);
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(-1, 0, 0));
            plot.drive(new BlockPos(1, 0, 0)).addCreativeCell().add(Items.IRON_INGOT);
            if (part) {
                plot.cable(O).part(Direction.UP, AEParts.INTERFACE,
                        iface -> iface.getInterfaceLogic().getConfig().setStack(0, stock));
            } else {
                plot.blockEntity(O, AEBlocks.INTERFACE,
                        iface -> iface.getInterfaceLogic().getConfig().setStack(0, stock));
            }
        });
        Supplier<GenericStackInv> storage = () -> part
                ? helper.getPart(O, Direction.UP, InterfacePart.class).getInterfaceLogic().getStorage()
                : helper.getBlockEntity(O, InterfaceBlockEntity.class).getInterfaceLogic().getStorage();
        var target = new SimpleContainer(9);
        helper.startSequence()
                .thenWaitUntil(() -> checkEquals(helper, 64L, total(storage.get(), iron()), "iron stocked"))
                .thenExecute(() -> {
                    var from = items(helper, O, Direction.UP);
                    var to = ContainerStorage.of(target, null);
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 64L, StorageUtil.move(from, to, v -> true, 64, tx),
                                "iron moved in the aborted transaction");
                    }
                    checkEquals(helper, 64L, total(storage.get(), iron()), "interface after the aborted transaction");
                    checkEquals(helper, 0, target.countItem(Items.IRON_INGOT), "target after the aborted transaction");
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 64L, StorageUtil.move(from, to, v -> true, 64, tx), "iron moved");
                        tx.commit();
                    }
                    checkEquals(helper, 64, target.countItem(Items.IRON_INGOT), "iron in the target");
                })
                .thenWaitUntil(() -> checkEquals(helper, 64L, total(storage.get(), iron()), "iron restocked"))
                .thenSucceed();
    }

    // T2: Fabric inserts into an ME interface with configured slots; fluids only in whole mB
    @GameTest(maxTicks = 100)
    public void t2InterfaceFabricInsert(GameTestHelper gameTest) {
        var helper = buildPlot(gameTest, plot -> plot.blockEntity(O, AEBlocks.INTERFACE, iface -> {
            iface.getInterfaceLogic().getConfig().setStack(0, new GenericStack(iron(), 1));
            iface.getInterfaceLogic().getConfig().setStack(1, new GenericStack(water(), 1));
        }));
        helper.startSequence().thenExecute(() -> {
            var inv = helper.getBlockEntity(O, InterfaceBlockEntity.class).getInterfaceLogic().getStorage();
            var items = items(helper, O, Direction.UP);
            try (var tx = Transaction.openOuter()) {
                checkEquals(helper, 10L, items.insert(ItemVariant.of(Items.IRON_INGOT), 10, tx), "inserted iron");
                checkEquals(helper, 5L, items.insert(ItemVariant.of(Items.DIRT), 5, tx), "inserted dirt");
                tx.commit();
            }
            checkEquals(helper, iron(), inv.getKey(0), "configured iron slot");
            checkEquals(helper, 10L, inv.getAmount(0), "iron in the configured slot");
            check(helper, !AEItemKey.of(Items.DIRT).equals(inv.getKey(0))
                    && !AEItemKey.of(Items.DIRT).equals(inv.getKey(1)), "dirt must not go into configured slots");

            var fluids = fluids(helper, O, Direction.UP);
            var water = FluidVariant.of(Fluids.WATER);
            try (var tx = Transaction.openOuter()) {
                checkEquals(helper, 0L, fluids.insert(water, 40, tx), "40 droplets (less than 1 mB)");
                tx.commit();
            }
            try (var tx = Transaction.openOuter()) {
                checkEquals(helper, FluidConstants.BUCKET, fluids.insert(water, FluidConstants.BUCKET, tx),
                        "1 bucket");
                tx.commit();
            }
            checkEquals(helper, water(), inv.getKey(1), "configured water slot");
            checkEquals(helper, 1000L, total(inv, water()), "water in mB");
            try (var tx = Transaction.openOuter()) {
                checkEquals(helper, FluidConstants.BUCKET, fluids.insert(water, FluidConstants.BUCKET + 40, tx),
                        "1 bucket + 40 droplets (only whole mB)");
                tx.commit();
            }
            checkEquals(helper, 2000L, total(inv, water()), "water in mB");
        }).thenSucceed();
    }

    // T3: storage bus on a vanilla chest and a double chest (shim provider)
    @GameTest(maxTicks = 200)
    public void t3StorageBusOnDoubleChest(GameTestHelper gameTest) {
        var left = new BlockPos(0, 0, -1);
        var right = new BlockPos(-1, 0, -1);
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(0, -1, 0));
            plot.cable(O).part(Direction.NORTH, AEParts.STORAGE_BUS);
            // Facing south, the left half connects to its west neighbour (the right half)
            plot.blockState(left, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH)
                    .setValue(ChestBlock.TYPE, ChestType.LEFT));
            plot.blockState(right, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH)
                    .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        });
        helper.startSequence()
                .thenExecute(() -> {
                    helper.getBlockEntity(left, ChestBlockEntity.class).setItem(0, new ItemStack(Items.GOLD_INGOT, 5));
                    helper.getBlockEntity(right, ChestBlockEntity.class).setItem(0,
                            new ItemStack(Items.IRON_INGOT, 10));
                })
                .thenWaitUntil(() -> {
                    checkEquals(helper, 10L, networkAmount(helper, O, iron()), "iron (other chest half)");
                    checkEquals(helper, 5L, networkAmount(helper, O, AEItemKey.of(Items.GOLD_INGOT)), "gold");
                })
                .thenExecute(() -> {
                    var inv = network(helper, O);
                    checkEquals(helper, 4L, inv.extract(iron(), 4, Actionable.MODULATE, source()), "extracted iron");
                    checkEquals(helper, 3L, inv.insert(AEItemKey.of(Items.DIAMOND), 3, Actionable.MODULATE, source()),
                            "inserted diamonds");
                    int iron = helper.getBlockEntity(left, ChestBlockEntity.class).countItem(Items.IRON_INGOT)
                            + helper.getBlockEntity(right, ChestBlockEntity.class).countItem(Items.IRON_INGOT);
                    int diamonds = helper.getBlockEntity(left, ChestBlockEntity.class).countItem(Items.DIAMOND)
                            + helper.getBlockEntity(right, ChestBlockEntity.class).countItem(Items.DIAMOND);
                    checkEquals(helper, 6, iron, "iron left in the chest");
                    checkEquals(helper, 3, diamonds, "diamonds in the chest");
                })
                .thenSucceed();
    }

    // T4: storage bus on a slotted Fabric inventory and on a non-slotted CombinedStorage
    @GameTest(maxTicks = 200)
    public void t4StorageBusOnFabricInventories(GameTestHelper gameTest) {
        var slottedPos = new BlockPos(0, 0, -1);
        var combinedPos = new BlockPos(0, 0, 1);
        var gold = AEItemKey.of(Items.GOLD_INGOT);
        var copper = AEItemKey.of(Items.COPPER_INGOT);
        var diamond = AEItemKey.of(Items.DIAMOND);
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(0, -1, 0));
            plot.cable(O).part(Direction.NORTH, AEParts.STORAGE_BUS).part(Direction.SOUTH, AEParts.STORAGE_BUS);
        });
        var level = helper.getLevel();
        TestSupport.placeTestBlock(helper, slottedPos, TestContent.INVENTORY);
        TestSupport.placeTestBlock(helper, combinedPos, TestContent.COMBINED_INVENTORY);
        TestContent.inventory(level, helper.absolutePos(slottedPos)).setItem(3, new ItemStack(Items.IRON_INGOT, 16));
        var slots = TestContent.combinedSlots(level, helper.absolutePos(combinedPos));
        slots.get(0).variant = ItemVariant.of(Items.GOLD_INGOT);
        slots.get(0).amount = 5;
        slots.get(1).variant = ItemVariant.of(Items.COPPER_INGOT);
        slots.get(1).amount = 4;
        slots.get(2).variant = ItemVariant.of(Items.DIAMOND);
        slots.get(2).amount = 3;
        helper.startSequence()
                .thenWaitUntil(() -> {
                    checkEquals(helper, 16L, networkAmount(helper, O, iron()), "iron (slotted inventory)");
                    checkEquals(helper, 5L, networkAmount(helper, O, gold), "gold (combined storage, slot 1)");
                    checkEquals(helper, 4L, networkAmount(helper, O, copper), "copper (combined storage, slot 2)");
                    checkEquals(helper, 0L, networkAmount(helper, O, diamond),
                            "diamonds (non-extractable slot, hidden by 'extractable only')");
                })
                .thenExecute(() -> {
                    var inv = network(helper, O);
                    checkEquals(helper, 2L, inv.extract(gold, 2, Actionable.MODULATE, source()), "extracted gold");
                    checkEquals(helper, 3L, slots.get(0).amount, "gold left in the combined storage");
                    checkEquals(helper, 6L, inv.extract(iron(), 6, Actionable.MODULATE, source()), "extracted iron");
                    checkEquals(helper, 10,
                            TestContent.inventory(level, helper.absolutePos(slottedPos)).countItem(Items.IRON_INGOT),
                            "iron left in the slotted inventory");
                    helper.getPart(O, Direction.SOUTH, StorageBusPart.class).getConfigManager()
                            .putSetting(Settings.STORAGE_FILTER, StorageFilter.NONE);
                })
                .thenWaitUntil(() -> checkEquals(helper, 3L, networkAmount(helper, O, diamond),
                        "diamonds once the storage bus shows non-extractable content"))
                .thenSucceed();
    }

    // T5: storage bus on a Fabric tank holding 1000 mB + 40 droplets
    @GameTest(maxTicks = 200)
    public void t5StorageBusOnFabricTank(GameTestHelper gameTest) {
        var tankPos = new BlockPos(0, 0, -1);
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(0, -1, 0));
            plot.cable(O).part(Direction.NORTH, AEParts.STORAGE_BUS);
        });
        TestSupport.placeTestBlock(helper, tankPos, TestContent.TANK);
        var tank = TestContent.tank(helper.getLevel(), helper.absolutePos(tankPos));
        tank.variant = FluidVariant.of(Fluids.WATER);
        tank.amount = FluidConstants.BUCKET + 40;
        helper.startSequence()
                .thenWaitUntil(() -> checkEquals(helper, 1000L, networkAmount(helper, O, water()), "water in mB"))
                .thenExecute(() -> {
                    var inv = network(helper, O);
                    checkEquals(helper, 1000L, inv.extract(water(), 1000, Actionable.MODULATE, source()),
                            "extracted mB");
                    checkEquals(helper, 40L, tank.amount, "droplets left in the tank");
                    // Near capacity: only whole mB are inserted
                    tank.amount = TestContent.TANK_CAPACITY - 120;
                    checkEquals(helper, 1L, inv.insert(water(), 5, Actionable.MODULATE, source()),
                            "inserted mB near capacity");
                    checkEquals(helper, TestContent.TANK_CAPACITY - 39, tank.amount, "droplets in the tank");
                })
                .thenSucceed();
    }

    // T6: storage bus on a water cauldron (Fabric's CauldronStorage through the fallback), emptied and refilled
    @GameTest(maxTicks = 200)
    public void t6StorageBusOnCauldron(GameTestHelper gameTest) {
        var cauldronPos = new BlockPos(0, 0, -1);
        var fullCauldron = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(0, -1, 0));
            // A cauldron can only be emptied entirely. ExternalStorageFacade's "extractable only" probe extracts 1
            // unit (its retry for all-or-nothing handlers repeats the same 1 unit), so with the default filter the
            // cauldron's water is hidden - on NeoForge as well. Show all content instead.
            plot.cable(O).part(Direction.NORTH, AEParts.STORAGE_BUS, (StorageBusPart bus) -> bus.getConfigManager()
                    .putSetting(Settings.STORAGE_FILTER, StorageFilter.NONE));
            plot.blockState(cauldronPos, fullCauldron);
        });
        helper.startSequence()
                .thenWaitUntil(() -> checkEquals(helper, 1000L, networkAmount(helper, O, water()), "water"))
                .thenExecute(() -> {
                    checkEquals(helper, 1000L, network(helper, O).extract(water(), 1000, Actionable.MODULATE, source()),
                            "extracted mB");
                    helper.assertBlockPresent(Blocks.CAULDRON, cauldronPos);
                })
                .thenWaitUntil(() -> checkEquals(helper, 0L, networkAmount(helper, O, water()), "water after draining"))
                .thenExecute(() -> helper.setBlock(cauldronPos, fullCauldron))
                .thenWaitUntil(() -> checkEquals(helper, 1000L, networkAmount(helper, O, water()), "water after refill"))
                .thenSucceed();
    }

    // T7: storage bus facing a Fabric storage block without block entity that is replaced by another one
    @GameTest(maxTicks = 200)
    public void t7StorageBusSeesReplacedFabricBlock(GameTestHelper gameTest) {
        var storagePos = new BlockPos(0, 0, -1);
        var diamond = AEItemKey.of(Items.DIAMOND);
        var emerald = AEItemKey.of(Items.EMERALD);
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(0, -1, 0));
            plot.cable(O).part(Direction.NORTH, AEParts.STORAGE_BUS);
        });
        TestSupport.placeTestBlock(helper, storagePos, TestContent.DIAMOND_STORAGE);
        helper.startSequence()
                .thenWaitUntil(() -> checkEquals(helper, 5L, networkAmount(helper, O, diamond), "diamonds"))
                .thenExecute(() -> TestSupport.placeTestBlock(helper, storagePos, TestContent.EMERALD_STORAGE))
                .thenWaitUntil(() -> {
                    checkEquals(helper, 7L, networkAmount(helper, O, emerald), "emeralds after the replacement");
                    checkEquals(helper, 0L, networkAmount(helper, O, diamond), "diamonds after the replacement");
                })
                .thenSucceed();
    }

    // T8: import and export buses (items and fluids) on Fabric inventories/tanks
    @GameTest(maxTicks = 300)
    public void t8ImportExportBusesOnFabricStorages(GameTestHelper gameTest) {
        var importItems = new BlockPos(0, 0, -1);
        var exportItems = new BlockPos(0, 0, 1);
        var importFluids = new BlockPos(-1, 0, 0);
        var exportFluids = new BlockPos(1, 0, 0);
        var gold = AEItemKey.of(Items.GOLD_INGOT);
        var helper = buildPlot(gameTest, plot -> {
            plot.creativeEnergyCell(new BlockPos(0, -1, 0));
            plot.storageDrive(new BlockPos(0, 1, 0));
            plot.cable(O)
                    .part(Direction.NORTH, AEParts.IMPORT_BUS)
                    .part(Direction.WEST, AEParts.IMPORT_BUS)
                    .part(Direction.SOUTH, AEParts.EXPORT_BUS, bus -> bus.getConfig().setStack(0,
                            new GenericStack(gold, 1)))
                    .part(Direction.EAST, AEParts.EXPORT_BUS, bus -> bus.getConfig().setStack(0,
                            new GenericStack(AEFluidKey.of(Fluids.LAVA), 1)));
        });
        var level = helper.getLevel();
        TestSupport.placeTestBlock(helper, importItems, TestContent.INVENTORY);
        TestSupport.placeTestBlock(helper, exportItems, TestContent.INVENTORY);
        TestSupport.placeTestBlock(helper, importFluids, TestContent.TANK);
        TestSupport.placeTestBlock(helper, exportFluids, TestContent.TANK);
        TestContent.inventory(level, helper.absolutePos(importItems)).setItem(0, new ItemStack(Items.IRON_INGOT, 8));
        var importTank = TestContent.tank(level, helper.absolutePos(importFluids));
        importTank.variant = FluidVariant.of(Fluids.WATER);
        importTank.amount = 2 * FluidConstants.BUCKET;
        var exportTank = TestContent.tank(level, helper.absolutePos(exportFluids));
        Container exportInventory = TestContent.inventory(level, helper.absolutePos(exportItems));
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                // The drive's cells are only available once the grid is powered
                .thenWaitUntil(() -> check(helper, network(helper, O).insert(gold, 1, Actionable.SIMULATE,
                        source()) == 1, "network storage available"))
                .thenExecute(() -> {
                    MEStorage inv = network(helper, O);
                    checkEquals(helper, 16L, inv.insert(gold, 16, Actionable.MODULATE, source()), "gold for export");
                    checkEquals(helper, 1000L, inv.insert(AEFluidKey.of(Fluids.LAVA), 1000, Actionable.MODULATE,
                            source()), "lava for export");
                })
                .thenWaitUntil(() -> {
                    checkEquals(helper, 8L, networkAmount(helper, O, iron()), "imported iron");
                    checkEquals(helper, 2000L, networkAmount(helper, O, water()), "imported water");
                    checkEquals(helper, 0L, importTank.amount, "water left in the import tank");
                    checkEquals(helper, 16, exportInventory.countItem(Items.GOLD_INGOT), "exported gold");
                    checkEquals(helper, FluidConstants.BUCKET, exportTank.amount, "exported lava (droplets)");
                })
                .thenSucceed();
    }

    // T9: item P2P: Fabric inserts into the input, the output faces a Fabric inventory
    @GameTest(maxTicks = 200)
    public void t9ItemP2PBetweenFabricStorages(GameTestHelper gameTest) {
        var outputTarget = new BlockPos(2, 0, 0);
        var helper = buildPlot(gameTest, plot -> P2PPlotHelper.placeTunnel(plot, AEParts.ITEM_P2P_TUNNEL));
        TestSupport.placeTestBlock(helper, outputTarget, TestContent.INVENTORY);
        var target = TestContent.inventory(helper.getLevel(), helper.absolutePos(outputTarget));
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                .thenIdle(5)
                .thenExecute(() -> {
                    var input = items(helper, new BlockPos(-1, 0, 0), Direction.WEST);
                    var iron = ItemVariant.of(Items.IRON_INGOT);
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 10L, input.insert(iron, 10, tx), "inserted (aborted)");
                    }
                    checkEquals(helper, 0, target.countItem(Items.IRON_INGOT), "target after the aborted transaction");
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 10L, input.insert(iron, 10, tx), "inserted");
                        tx.commit();
                    }
                    checkEquals(helper, 10, target.countItem(Items.IRON_INGOT), "iron that passed the tunnel");
                })
                .thenSucceed();
    }

    // T10: fluid P2P: Fabric inserts into the input, output on a Fabric tank or a cauldron
    @GameTest(maxTicks = 200)
    public void t10FluidP2PIntoFabricTank(GameTestHelper gameTest) {
        var outputTarget = new BlockPos(2, 0, 0);
        var helper = buildPlot(gameTest, plot -> P2PPlotHelper.placeTunnel(plot, AEParts.FLUID_P2P_TUNNEL));
        TestSupport.placeTestBlock(helper, outputTarget, TestContent.TANK);
        var tank = TestContent.tank(helper.getLevel(), helper.absolutePos(outputTarget));
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                .thenIdle(5)
                .thenExecute(() -> {
                    var input = fluids(helper, new BlockPos(-1, 0, 0), Direction.WEST);
                    var water = FluidVariant.of(Fluids.WATER);
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, 0L, input.insert(water, 40, tx), "40 droplets");
                        checkEquals(helper, FluidConstants.BUCKET, input.insert(water, FluidConstants.BUCKET + 40, tx),
                                "1 bucket + 40 droplets");
                        tx.commit();
                    }
                    checkEquals(helper, FluidConstants.BUCKET, tank.amount, "droplets that passed the tunnel");
                })
                .thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void t10FluidP2PIntoCauldron(GameTestHelper gameTest) {
        var outputTarget = new BlockPos(2, 0, 0);
        var helper = buildPlot(gameTest, plot -> {
            P2PPlotHelper.placeTunnel(plot, AEParts.FLUID_P2P_TUNNEL);
            plot.block(outputTarget, Blocks.CAULDRON);
        });
        helper.startSequence()
                .thenWaitUntil(helper::checkAllInitialized)
                .thenIdle(5)
                .thenExecute(() -> {
                    var input = fluids(helper, new BlockPos(-1, 0, 0), Direction.WEST);
                    try (var tx = Transaction.openOuter()) {
                        checkEquals(helper, FluidConstants.BUCKET,
                                input.insert(FluidVariant.of(Fluids.WATER), 2 * FluidConstants.BUCKET, tx),
                                "droplets accepted by the cauldron");
                        tx.commit();
                    }
                    helper.assertBlockState(outputTarget,
                            state -> state.is(Blocks.WATER_CAULDRON) && state.getValue(LayeredCauldronBlock.LEVEL) == 3,
                            state -> net.minecraft.network.chat.Component.literal("full water cauldron, was " + state));
                })
                .thenSucceed();
    }

    // T20: Fabric transaction nesting with AE2's journals
    @GameTest(maxTicks = 100)
    public void t20NestedFabricTransactionsOnInterface(GameTestHelper gameTest) {
        var helper = buildPlot(gameTest, plot -> plot.block(O, AEBlocks.INTERFACE));
        helper.startSequence().thenExecute(() -> {
            var inv = helper.getBlockEntity(O, InterfaceBlockEntity.class).getInterfaceLogic().getStorage();
            var items = items(helper, O, Direction.UP);
            var iron = ItemVariant.of(Items.IRON_INGOT);
            try (var outer = Transaction.openOuter()) {
                checkEquals(helper, 10L, items.insert(iron, 10, outer), "inserted in the outer transaction");
                try (var nested = outer.openNested()) {
                    checkEquals(helper, 5L, items.insert(iron, 5, nested), "inserted in the nested transaction");
                    checkEquals(helper, 15L, total(inv, iron()), "iron seen inside the nested transaction");
                    // aborted
                }
                checkEquals(helper, 10L, total(inv, iron()), "iron after the nested abort");
                // AE2's own transactions can't be opened as root while a Fabric transaction is open
                boolean threw = false;
                try (var root = appeng.shim.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                    root.commit();
                } catch (IllegalStateException e) {
                    threw = true;
                }
                check(helper, threw, "Transaction.openRoot() must throw while a Fabric transaction is open");
                outer.commit();
            }
            checkEquals(helper, 10L, total(inv, iron()), "iron after the outer commit");
            try (var outer = Transaction.openOuter()) {
                items.insert(iron, 7, outer);
                // aborted
            }
            checkEquals(helper, 10L, total(inv, iron()), "iron after an aborted outer transaction");
        }).thenSucceed();
    }
}
