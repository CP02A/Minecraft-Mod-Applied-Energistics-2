package appeng.fabric.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.EmptyItemFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.FullItemFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleItemStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluids;

import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyItem;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * Test-only blocks and items (namespace {@code ae2_gametest}) that implement the Fabric Transfer API and Team Reborn
 * Energy directly, standing in for the blocks and items of other Fabric mods. They have no NeoForge capability
 * providers, so AE2 reaches them through the shim's fallback to the Fabric lookups, and the bridge is exercised rather
 * than the shim's vanilla providers.
 * <p>
 * The blocks have no block entity: their storages are kept here by position, and are reset when a test places the
 * block ({@link #reset}).
 */
public class TestContent implements ModInitializer {
    public static final String MOD_ID = "ae2_gametest";

    public static final long TANK_CAPACITY = 16 * FluidConstants.BUCKET;
    public static final long ENERGY_CAPACITY = 1_000_000;
    public static final long BATTERY_CAPACITY = 100_000;

    /**
     * A slotted 9 slot inventory ({@link ContainerStorage}).
     */
    public static Block INVENTORY;
    /**
     * A non-slotted {@link CombinedStorage} of 3 single item slots; the third can't be extracted from.
     */
    public static Block COMBINED_INVENTORY;
    /**
     * A single fluid tank of {@link #TANK_CAPACITY}.
     */
    public static Block TANK;
    /**
     * A Team Reborn energy storage ({@link SimpleEnergyStorage}).
     */
    public static Block ENERGY;
    /**
     * Two storages without block entity that hold fixed starting contents (5 diamonds / 7 emeralds), to test that AE2
     * notices when one is replaced by the other.
     */
    public static Block DIAMOND_STORAGE;
    public static Block EMERALD_STORAGE;

    /**
     * Empty and full (1 bucket of water) fluid container items ({@link EmptyItemFluidStorage},
     * {@link FullItemFluidStorage}).
     */
    public static Item EMPTY_CELL;
    public static Item WATER_CELL;
    /**
     * A Team Reborn energy item ({@link SimpleEnergyItem}).
     */
    public static Item BATTERY;

    public static final Map<GlobalPos, SimpleContainer> INVENTORIES = new HashMap<>();
    public static final Map<GlobalPos, List<SingleItemStorage>> COMBINED_SLOTS = new HashMap<>();
    public static final Map<GlobalPos, SingleVariantStorage<FluidVariant>> TANKS = new HashMap<>();
    public static final Map<GlobalPos, SimpleEnergyStorage> ENERGY_STORAGES = new HashMap<>();
    public static final Map<GlobalPos, SingleItemStorage> FIXED_STORAGES = new HashMap<>();

    @Override
    public void onInitialize() {
        INVENTORY = block("inventory");
        COMBINED_INVENTORY = block("combined_inventory");
        TANK = block("tank");
        ENERGY = block("energy");
        DIAMOND_STORAGE = block("diamond_storage");
        EMERALD_STORAGE = block("emerald_storage");
        EMPTY_CELL = item("empty_cell", 16);
        WATER_CELL = item("water_cell", 1);
        BATTERY = item("battery", 16);

        ItemStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> ContainerStorage
                .of(inventory(level, pos), side), INVENTORY);
        ItemStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> new CombinedStorage<>(
                combinedSlots(level, pos)), COMBINED_INVENTORY);
        FluidStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> tank(level, pos), TANK);
        EnergyStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> energy(level, pos), ENERGY);
        ItemStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> fixed(level, pos, Items.DIAMOND, 5),
                DIAMOND_STORAGE);
        ItemStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> fixed(level, pos, Items.EMERALD, 7),
                EMERALD_STORAGE);

        FluidStorage.combinedItemApiProvider(EMPTY_CELL).register(
                context -> new EmptyItemFluidStorage(context, WATER_CELL, Fluids.WATER, FluidConstants.BUCKET));
        FluidStorage.combinedItemApiProvider(WATER_CELL).register(
                context -> new FullItemFluidStorage(context, EMPTY_CELL, FluidVariant.of(Fluids.WATER),
                        FluidConstants.BUCKET));
        EnergyStorage.ITEM.registerForItems(
                (stack, context) -> SimpleEnergyItem.createStorage(context, BATTERY_CAPACITY, 10_000, 10_000),
                BATTERY);
    }

    private static Block block(String name) {
        var key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, name));
        return Registry.register(BuiltInRegistries.BLOCK, key, new Block(BlockBehaviour.Properties.of().setId(key)));
    }

    private static Item item(String name, int stackSize) {
        var key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, name));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new Item(new Item.Properties().setId(key).stacksTo(stackSize)));
    }

    private static GlobalPos key(Level level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos.immutable());
    }

    /**
     * Forgets the storage of a test block, so that a test starts with the block's initial contents.
     */
    public static void reset(Level level, BlockPos pos) {
        var key = key(level, pos);
        INVENTORIES.remove(key);
        COMBINED_SLOTS.remove(key);
        TANKS.remove(key);
        ENERGY_STORAGES.remove(key);
        FIXED_STORAGES.remove(key);
    }

    public static SimpleContainer inventory(Level level, BlockPos pos) {
        return INVENTORIES.computeIfAbsent(key(level, pos), k -> new SimpleContainer(9));
    }

    public static List<SingleItemStorage> combinedSlots(Level level, BlockPos pos) {
        return COMBINED_SLOTS.computeIfAbsent(key(level, pos), k -> {
            var slots = new ArrayList<SingleItemStorage>();
            slots.add(itemSlot(64));
            slots.add(itemSlot(64));
            // The third slot can't be extracted from (extract returns 0)
            slots.add(new SingleItemStorage() {
                @Override
                protected long getCapacity(ItemVariant variant) {
                    return 64;
                }

                @Override
                protected boolean canExtract(ItemVariant variant) {
                    return false;
                }
            });
            return slots;
        });
    }

    public static SingleVariantStorage<FluidVariant> tank(Level level, BlockPos pos) {
        return TANKS.computeIfAbsent(key(level, pos), k -> new SingleVariantStorage<>() {
            @Override
            protected FluidVariant getBlankVariant() {
                return FluidVariant.blank();
            }

            @Override
            protected long getCapacity(FluidVariant variant) {
                return TANK_CAPACITY;
            }
        });
    }

    public static SimpleEnergyStorage energy(Level level, BlockPos pos) {
        return ENERGY_STORAGES.computeIfAbsent(key(level, pos),
                k -> new SimpleEnergyStorage(ENERGY_CAPACITY, ENERGY_CAPACITY, ENERGY_CAPACITY));
    }

    private static SingleItemStorage fixed(Level level, BlockPos pos, Item item, int count) {
        return FIXED_STORAGES.computeIfAbsent(key(level, pos), k -> {
            var slot = itemSlot(64);
            slot.variant = ItemVariant.of(item);
            slot.amount = count;
            return slot;
        });
    }

    public static SingleItemStorage itemSlot(long capacity) {
        return new SingleItemStorage() {
            @Override
            protected long getCapacity(ItemVariant variant) {
                return capacity;
            }
        };
    }
}
