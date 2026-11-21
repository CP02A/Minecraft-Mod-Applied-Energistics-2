package appeng.fabric.gametest;

import static appeng.fabric.gametest.TestSupport.buildPlot;
import static appeng.fabric.gametest.TestSupport.check;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.material.PushReaction;

import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.crafting.CraftingEvent;
import appeng.shim.neoforged.neoforge.capabilities.BlockCapabilityCache;
import appeng.shim.neoforged.neoforge.capabilities.Capabilities;
import appeng.shim.neoforged.neoforge.common.NeoForge;
import appeng.shim.neoforged.neoforge.event.entity.player.PlayerEvent;
import appeng.shim.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Block/item hooks and events the shim implements with mixins or Fabric events (docs/fabric-port-gaps.md sections 2 and
 * 3), checked where AE2 depends on them on a server.
 */
public class HookTests {
    private static final AtomicInteger CRAFTED_EVENTS = new AtomicInteger();
    private static final AtomicReference<ItemStack> LAST_CRAFTED = new AtomicReference<>(ItemStack.EMPTY);

    static {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.ItemCraftedEvent.class, event -> {
            CRAFTED_EVENTS.incrementAndGet();
            LAST_CRAFTED.set(event.getCrafting().copy());
        });
    }

    // BlockCapabilityCache listeners fire when a block without block entity is replaced (LevelChunkCapabilityMixin)
    @GameTest
    public void capabilityCacheInvalidatedOnBlockReplace(GameTestHelper helper) {
        var pos = new BlockPos(1, 1, 1);
        var abs = helper.absolutePos(pos);
        TestContent.reset(helper.getLevel(), abs);
        helper.setBlock(pos, TestContent.DIAMOND_STORAGE);
        var invalidations = new AtomicInteger();
        var cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, helper.getLevel(), abs, Direction.UP,
                () -> true, invalidations::incrementAndGet);
        var handler = cache.getCapability();
        helper.assertTrue(handler != null, Component.literal("NeoForge item capability of a Fabric-only block"));
        helper.assertValueEqual(handler.getResource(0), ItemResource.of(Items.DIAMOND), "first block's content");
        int before = invalidations.get();
        TestContent.reset(helper.getLevel(), abs);
        helper.setBlock(pos, TestContent.EMERALD_STORAGE);
        helper.assertTrue(invalidations.get() > before,
                Component.literal("the cache listener must fire when the block is replaced"));
        handler = cache.getCapability();
        helper.assertTrue(handler != null, Component.literal("capability after the replacement"));
        helper.assertValueEqual(handler.getResource(0), ItemResource.of(Items.EMERALD), "second block's content");
        helper.succeed();
    }

    // Fabric storages seen through the shim keep Fabric's transaction semantics
    @GameTest
    public void fabricOnlyBlockThroughNeoForgeCapability(GameTestHelper helper) {
        var pos = new BlockPos(1, 1, 1);
        var abs = helper.absolutePos(pos);
        TestContent.reset(helper.getLevel(), abs);
        helper.setBlock(pos, TestContent.INVENTORY);
        SimpleContainer container = TestContent.inventory(helper.getLevel(), abs);
        var handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, abs, Direction.UP);
        helper.assertTrue(handler != null, Component.literal("NeoForge item capability of a Fabric-only block"));
        helper.assertValueEqual(handler.size(), 9, "slots");
        try (var tx = appeng.shim.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(ItemResource.of(Items.IRON_INGOT), 5, tx), 5, "inserted");
        }
        helper.assertValueEqual(container.countItem(Items.IRON_INGOT), 0, "iron after the aborted transaction");
        try (var tx = appeng.shim.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(ItemResource.of(Items.IRON_INGOT), 5, tx), 5, "inserted");
            tx.commit();
        }
        helper.assertValueEqual(container.countItem(Items.IRON_INGOT), 5, "iron after the commit");
        helper.assertValueEqual(ItemVariant.of(container.getItem(0)), ItemVariant.of(Items.IRON_INGOT), "slot 0");
        helper.succeed();
    }

    // IBlockExtension.isLadder: a cable anchor makes the cable bus climbable (LivingEntityClimbableMixin)
    @GameTest
    public void cableAnchorIsLadder(GameTestHelper gameTest) {
        var anchored = new BlockPos(-1, 1, 0);
        var plain = new BlockPos(1, 1, 0);
        var helper = buildPlot(gameTest, plot -> {
            plot.cable(anchored).part(Direction.NORTH, AEParts.CABLE_ANCHOR);
            plot.cable(plain);
        });
        var climbing = helper.spawn(EntityTypes.PIG, anchored);
        var notClimbing = helper.spawn(EntityTypes.PIG, plain);
        climbing.setOnGround(false);
        notClimbing.setOnGround(false);
        check(helper, climbing.onClimbable(), "an entity in a cable bus with a cable anchor can climb");
        check(helper, !notClimbing.onClimbable(), "an entity in a cable bus without anchor can't climb");
        climbing.discard();
        notClimbing.discard();
        helper.succeed();
    }

    // IBlockExtension.getPistonPushReaction (BlockStatePushReactionMixin): quartz buds/budding quartz pop
    @GameTest(maxTicks = 40)
    public void quartzBlocksPopWhenPushed(GameTestHelper helper) {
        helper.assertValueEqual(AEBlocks.FLAWED_BUDDING_QUARTZ.block().defaultBlockState().getPistonPushReaction(),
                PushReaction.POPPED, "budding quartz push reaction");
        helper.assertValueEqual(AEBlocks.QUARTZ_CLUSTER.block().defaultBlockState().getPistonPushReaction(),
                PushReaction.POPPED, "quartz cluster push reaction");

        var piston = new BlockPos(1, 1, 1);
        var pushed = piston.east();
        helper.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        helper.setBlock(pushed, AEBlocks.FLAWED_BUDDING_QUARTZ.block());
        helper.setBlock(piston.below(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(AEBlocks.FLAWED_BUDDING_QUARTZ.block(), pushed);
            helper.assertBlockNotPresent(AEBlocks.FLAWED_BUDDING_QUARTZ.block(), pushed.east());
        });
    }

    // IBlockExtension.onBlockExploded (BlockBehaviourExplosionMixin): matrix frames are immune to explosions
    @GameTest
    public void matrixFrameSurvivesExplosion(GameTestHelper helper) {
        var frame = new BlockPos(2, 1, 2);
        var stone = new BlockPos(3, 1, 2);
        helper.setBlock(frame, AEBlocks.MATRIX_FRAME.block());
        helper.setBlock(stone, Blocks.STONE);
        var center = helper.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(frame).add(0.5, 0, 0));
        helper.getLevel().explode(null, center.x, center.y, center.z, 3.0f, Level.ExplosionInteraction.TNT);
        helper.assertBlockPresent(AEBlocks.MATRIX_FRAME.block(), frame);
        helper.assertBlockNotPresent(Blocks.STONE, stone);
        helper.succeed();
    }

    // IBlockExtension.canEntityDestroy (WitherSkullDestroyMixin): wither skulls can't break matrix frames
    @GameTest
    public void witherSkullCantDestroyMatrixFrame(GameTestHelper helper) {
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, AEBlocks.MATRIX_FRAME.block());
        var level = helper.getLevel();
        var abs = helper.absolutePos(pos);
        var skull = new WitherSkull(EntityTypes.WITHER_SKULL, level);
        skull.setDangerous(true);
        var frameState = level.getBlockState(abs);
        helper.assertValueEqual(skull.getBlockExplosionResistance(null, level, abs, frameState,
                frameState.getFluidState(), 100f), 100f, "matrix frame resistance against a dangerous wither skull");
        var stoneState = Blocks.STONE.defaultBlockState();
        helper.assertValueEqual(skull.getBlockExplosionResistance(null, level, abs, stoneState,
                stoneState.getFluidState(), 100f), 0.8f, "stone resistance against a dangerous wither skull");
        helper.succeed();
    }

    // PlayerEvent.ItemCraftedEvent posted by AE2's auto crafting reaches listeners on the shim's event bus
    @GameTest
    public void autoCraftingPostsItemCraftedEvent(GameTestHelper helper) {
        int before = CRAFTED_EVENTS.get();
        CraftingEvent.fireAutoCraftingEvent(helper.getLevel(), null, new ItemStack(Items.STICK, 4),
                new SimpleContainer(9));
        helper.assertValueEqual(CRAFTED_EVENTS.get(), before + 1, "ItemCraftedEvents received");
        helper.assertTrue(LAST_CRAFTED.get().is(Items.STICK) && LAST_CRAFTED.get().getCount() == 4,
                Component.literal("crafted stack " + LAST_CRAFTED.get()));
        helper.succeed();
    }
}
