package appeng.fabric.clientgametest;

import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import guideme.GuidesCommon;
import guideme.PageAnchor;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.me.items.CraftingTermScreen;
import appeng.core.definitions.AEAttachmentTypes;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.items.tools.GuideItem;
import appeng.me.helpers.BaseActionSource;
import appeng.server.testworld.PlotBuilder;

/**
 * The scenes of {@link AE2ScreenshotClientGameTest}. Each one builds what it shows around {@link Shots#origin()} (the
 * ground at world 0,0), places the camera and takes its screenshots. Scenes are independent: each starts with
 * {@link Shots#reset()}.
 */
final class Scenes {
    record Scene(String name, Consumer<Shots> body) {
        void run(Shots shots) {
            body.accept(shots);
        }
    }

    static final List<Scene> ALL = List.of(
            new Scene("cables", Scenes::cables),
            new Scene("parts", Scenes::partsFacadesP2P),
            new Scene("storage", Scenes::storageBlocks),
            new Scene("terminals", Scenes::terminals),
            new Scene("lights", Scenes::lights),
            new Scene("guidebook", Scenes::guidebook),
            new Scene("spatial_sky", Scenes::spatialSky),
            new Scene("key_bindings", Scenes::keyBindings),
            // Optional integrations, skipped unless the mods are loaded (-PwithIntegrations)
            new Scene("jei", IntegrationScenes::jeiInscriber),
            new Scene("jade", IntegrationScenes::jadeTooltips));

    private Scenes() {
    }

    /**
     * The title screen after startup (AE2's resources loaded without errors).
     */
    static void titleScreen(Shots shots) {
        shots.context().waitForScreen(TitleScreen.class);
        // The splash text and the panorama change between runs: compare only the stable part
        shots.screenshot("title_screen", false);
    }

    /**
     * Glass, covered, smart and dense smart cables in all 17 colours: per-vertex colours (tint) of the cable quads.
     */
    static void cables(Shots shots) {
        shots.reset();
        shots.buildPlot(BlockPos.ZERO, plot -> {
            var colors = AEColor.values();
            for (int i = 0; i < colors.length; i++) {
                var x = i - 8;
                plot.cable(x + " 0 [0,2]", AEParts.GLASS_CABLE, colors[i]);
                plot.cable(x + " 2 [0,2]", AEParts.COVERED_CABLE, colors[i]);
                plot.cable(x + " 4 [0,2]", AEParts.SMART_CABLE, colors[i]);
                plot.cable(x + " 6 [0,2]", AEParts.SMART_DENSE_CABLE, colors[i]);
            }
        });
        shots.camera(0, 4, -8, 0, 15);
        shots.screenshot("cables");
    }

    /**
     * Parts on a powered cable (buses, terminal, monitors), facades (opaque, translucent, tinted grass) and P2P tunnels
     * with fixed frequencies (frequency colours).
     */
    static void partsFacadesP2P(Shots shots) {
        shots.reset();
        shots.buildPlot(BlockPos.ZERO, plot -> {
            plot.creativeEnergyCell("0 0 1");
            // A powered line of parts facing the camera (north)
            plot.cable("[-6,6] 1 1", AEParts.COVERED_CABLE, AEColor.TRANSPARENT);
            plot.part("-6 1 1", Direction.NORTH, AEParts.IMPORT_BUS);
            plot.part("-5 1 1", Direction.NORTH, AEParts.EXPORT_BUS);
            plot.part("-4 1 1", Direction.NORTH, AEParts.STORAGE_BUS);
            plot.part("-3 1 1", Direction.NORTH, AEParts.LEVEL_EMITTER);
            plot.part("-2 1 1", Direction.NORTH, AEParts.TERMINAL);
            plot.part("-1 1 1", Direction.NORTH, AEParts.CRAFTING_TERMINAL);
            plot.part("0 1 1", Direction.NORTH, AEParts.PATTERN_ENCODING_TERMINAL);
            plot.part("1 1 1", Direction.NORTH, AEParts.INTERFACE);
            plot.part("2 1 1", Direction.NORTH, AEParts.PATTERN_PROVIDER);
            plot.part("3 1 1", Direction.NORTH, AEParts.ANNIHILATION_PLANE);
            plot.part("4 1 1", Direction.NORTH, AEParts.FORMATION_PLANE);
            plot.part("5 1 1", Direction.NORTH, AEParts.STORAGE_MONITOR, monitor -> {
                monitor.setConfiguredItem(AEItemKey.of(Items.DIAMOND));
                monitor.setLocked(true);
            });
            plot.part("6 1 1", Direction.NORTH, AEParts.TOGGLE_BUS);

            // Facades on the north side of a cable line
            ItemLike[] facades = { Blocks.STONE, Blocks.OAK_PLANKS, Blocks.GLASS, Blocks.GRASS_BLOCK,
                    Blocks.BRICKS, Blocks.OAK_LEAVES, AEBlocks.SKY_STONE_BLOCK, AEBlocks.QUARTZ_GLASS,
                    AEBlocks.FLUIX_BLOCK, Blocks.GOLD_BLOCK };
            plot.cable("[-5,4] 3 1", AEParts.GLASS_CABLE, AEColor.TRANSPARENT);
            for (int i = 0; i < facades.length; i++) {
                plot.facade((i - 5) + " 3 1", Direction.NORTH, facades[i]);
            }

            // P2P tunnels with fixed frequencies (tunnels are not placeable on dense cables)
            plot.cable("[-4,5] 5 1", AEParts.COVERED_CABLE, AEColor.TRANSPARENT);
            // Powered through a riser from the parts line (frequency colours are only bright on active tunnels)
            plot.cable("5 [2,4] 1", AEParts.COVERED_CABLE, AEColor.TRANSPARENT);
            short[] frequencies = { 0x1234, 0x0F0F, 0x7A5C, (short) 0xC0DE, 0x0001, 0x4321, (short) 0xBEEF,
                    (short) 0xFFFF };
            for (int i = 0; i < frequencies.length; i++) {
                short frequency = frequencies[i];
                plot.part((i - 4) + " 5 1", Direction.NORTH, AEParts.ME_P2P_TUNNEL,
                        tunnel -> tunnel.setFrequency(frequency));
            }
        });
        // Let the grid boot so the parts show their powered state
        shots.context().waitTicks(40);
        String p2p = shots.computeOnServer(server -> {
            var host = appeng.api.parts.PartHelper.getPartHost(server.overworld(), shots.origin().offset(0, 5, 1));
            return host == null ? "no host" : String.valueOf(host.getPart(Direction.NORTH));
        });
        String p2pClient = shots.computeOnClient(mc -> {
            var host = appeng.api.parts.PartHelper.getPartHost(mc.level, shots.origin().offset(0, 5, 1));
            return host == null ? "no host" : String.valueOf(host.getPart(Direction.NORTH));
        });
        shots.check("p2p", p2p.contains("P2P") && p2pClient.contains("P2P"), "P2P tunnel exists: server " + p2p
                + ", client " + p2pClient);
        // The cable bus model (level-aware collectParts with the part's model data) yields the frequency quads
        int frequencyQuads = shots.computeOnClient(mc -> {
            var pos = shots.origin().offset(0, 5, 1);
            var state = mc.level.getBlockState(pos);
            var model = mc.getModelManager().getBlockStateModelSet().get(state);
            var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>();
            model.collectParts(mc.level, pos, state, net.minecraft.util.RandomSource.create(0), parts);
            return parts.stream().filter(p -> p.getClass().getName().contains("P2PFrequencyPartModel"))
                    .mapToInt(p -> p.getQuads(null).size()).sum();
        });
        shots.check("p2p_model", frequencyQuads == 96, "P2P frequency quads in the cable bus model: "
                + frequencyQuads + " (expected 96)");
        shots.camera(0, 3.5, -6, 0, 5);
        shots.screenshot("parts_facades_p2p");
        // Close-up of the tunnels from behind: the frequency colours (per-vertex coloured quads) are on their back
        shots.camera(0.5, 5.5, 3.4, 180, 0);
        shots.screenshot("p2p_close");
    }

    /**
     * ME chest and drives with cells (cell models and status LEDs), powered by a creative energy cell.
     */
    static void storageBlocks(Shots shots) {
        shots.reset();
        shots.buildPlot(BlockPos.ZERO, plot -> {
            plot.block("[-3,3] 0 1", AEBlocks.CREATIVE_ENERGY_CELL);
            plot.blockEntity("-3 1 1", AEBlocks.ME_CHEST, chest -> chest.setCell(filledCell(
                    AEItems.ITEM_CELL_1K.stack(), AEItemKey.of(Items.DIAMOND), 64)));
            plot.blockEntity("-2 1 1", AEBlocks.ME_CHEST, chest -> chest.setCell(filledCell(
                    AEItems.FLUID_CELL_4K.stack(), AEFluidKey.of(Fluids.WATER), 8L * AEFluidKey.AMOUNT_BUCKET)));
            plot.block("-1 1 1", AEBlocks.ME_CHEST);
            plot.blockEntity("[0,1] 1 1", AEBlocks.DRIVE, drive -> {
                var cells = drive.getInternalInventory();
                cells.addItems(AEItems.ITEM_CELL_1K.stack());
                cells.addItems(AEItems.ITEM_CELL_4K.stack());
                cells.addItems(AEItems.ITEM_CELL_16K.stack());
                cells.addItems(AEItems.ITEM_CELL_64K.stack());
                cells.addItems(AEItems.ITEM_CELL_256K.stack());
                cells.addItems(AEItems.FLUID_CELL_1K.stack());
                cells.addItems(AEItems.FLUID_CELL_64K.stack());
                cells.addItems(AEItems.CREATIVE_CELL.stack());
                // Full: orange/red LED
                cells.addItems(filledCell(AEItems.ITEM_CELL_1K.stack(), AEItemKey.of(Items.COBBLESTONE),
                        Integer.MAX_VALUE));
            });
            plot.block("[2,3] 1 1", AEBlocks.DRIVE);
            plot.block("[-3,3] 2 1", AEBlocks.ENERGY_CELL);
        });
        shots.context().waitTicks(40);
        shots.camera(0, 2.2, -3.5, 0, 10);
        shots.screenshot("storage_chest_drive");
    }

    private static ItemStack filledCell(ItemStack cell, AEKey what, long amount) {
        var inv = StorageCells.getCellInventory(cell, null);
        inv.insert(what, amount, Actionable.MODULATE, new BaseActionSource());
        return cell;
    }

    /**
     * An ME terminal and a crafting terminal on a network with a drive full of items, opened by right clicking them.
     */
    static void terminals(Shots shots) {
        shots.reset();
        shots.buildPlot(BlockPos.ZERO, Scenes::terminalNetwork);
        shots.context().waitTicks(40);
        shots.camera(0.5, 1.6, -1.5, 0, 0);

        openPart(shots, new BlockPos(0, 1, 0));
        shots.context().waitFor(mc -> mc.gui.screen() instanceof MEStorageScreen<?>
                && !(mc.gui.screen() instanceof CraftingTermScreen<?>));
        settleScreen(shots);
        shots.screenshot("terminal");
        closeScreen(shots);

        openPart(shots, new BlockPos(1, 1, 0));
        shots.context().waitFor(mc -> mc.gui.screen() instanceof CraftingTermScreen<?>);
        settleScreen(shots);
        shots.screenshot("crafting_terminal");
        closeScreen(shots);
    }

    /**
     * At night: a smart cable line with terminals, built unpowered and then connected to power (like a player does),
     * so the client has to pick up the state change. The terminal screens and the smart cable channel indicators are
     * emissive and must light up.
     */
    static void lights(Shots shots) {
        shots.reset();
        shots.command("time set midnight");
        try {
            // Terminals at the west end, a long smart cable run to the east, far from their block light
            shots.buildPlot(BlockPos.ZERO, plot -> {
                plot.cable("[-15,15] 1 1", AEParts.SMART_CABLE, AEColor.TRANSPARENT);
                plot.part("-15 1 1", Direction.NORTH, AEParts.TERMINAL);
                plot.part("-14 1 1", Direction.NORTH, AEParts.CRAFTING_TERMINAL);
                plot.part("-13 1 1", Direction.NORTH, AEParts.PATTERN_ENCODING_TERMINAL);
                // Channels must flow through the far segment: a fourth device at the east end
                plot.part("15 1 1", Direction.NORTH, AEParts.TERMINAL);
            });
            shots.camera(10.5, 1.5, -1.5, 0, 0);
            shots.context().waitTicks(20);
            shots.screenshot("lights_unpowered");

            // Connect power after the client has rendered the unpowered network
            shots.buildPlot(BlockPos.ZERO, plot -> plot.creativeEnergyCell("-16 1 1"));
            shots.context().waitTicks(40);
            shots.connection().waitForChunksRender();

            var cablePos = shots.origin().offset(10, 1, 1);
            var terminalPos = shots.origin().offset(15, 1, 1);
            String client = shots.computeOnClient(mc -> describeLights(mc.level, cablePos, terminalPos)
                    + " blockLight=" + mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, cablePos));
            shots.check("lights_state", client.contains("powered=true"), "client " + client);

            // Emissive quads in the meshed models (terminal screens from json, smart cable channels from code)
            String emissive = shots.computeOnClient(mc -> "terminal " + emissiveQuads(mc, terminalPos)
                    + ", cable " + emissiveQuads(mc, cablePos));
            shots.check("lights_emissive", !emissive.contains(" 0/"), "emissive quads: " + emissive);
            shots.screenshot("lights_powered");
            shots.command("time set noon");
            shots.context().waitTicks(5);
            shots.screenshot("lights_powered_day");

            // With a controller: the network the player builds in survival (cell powers the controller)
            shots.reset();
            shots.buildPlot(BlockPos.ZERO, plot -> {
                plot.cable("[-3,3] 1 1", AEParts.SMART_CABLE, AEColor.TRANSPARENT);
                plot.part("-2 1 1", Direction.NORTH, AEParts.TERMINAL);
                plot.part("0 1 1", Direction.NORTH, AEParts.CRAFTING_TERMINAL);
                plot.part("2 1 1", Direction.NORTH, AEParts.PATTERN_ENCODING_TERMINAL);
                plot.creativeEnergyCell("-4 0 1");
            });
            shots.camera(0.5, 1.5, -2.5, 0, 0);
            shots.context().waitTicks(20);
            shots.screenshot("lights_controller_before");
            shots.buildPlot(BlockPos.ZERO, plot -> plot.block("-4 1 1", AEBlocks.CONTROLLER));
            shots.context().waitTicks(60);
            shots.connection().waitForChunksRender();
            var cPos = shots.origin().offset(-1, 1, 1);
            var tPos = shots.origin().offset(-2, 1, 1);
            String server2 = shots.computeOnServer(s -> describeLights(s.overworld(), cPos, tPos));
            String client2 = shots.computeOnClient(mc -> describeLights(mc.level, cPos, tPos));
            shots.check("lights_controller_state", client2.contains("powered=true") && !client2.contains("channels 0/0"),
                    "server " + server2 + ", client " + client2);
            shots.screenshot("lights_controller_after");
        } finally {
            shots.command("time set noon");
        }
    }

    private static String describeLights(net.minecraft.world.level.Level level, BlockPos cablePos,
            BlockPos terminalPos) {
        var cableHost = appeng.api.parts.PartHelper.getPartHost(level, cablePos);
        var terminalHost = appeng.api.parts.PartHelper.getPartHost(level, terminalPos);
        String channels = "?";
        if (cableHost != null && cableHost.getPart(null) instanceof appeng.parts.networking.CablePart cable) {
            channels = cable.getChannelsOnSide(Direction.EAST) + "/" + cable.getChannelsOnSide(Direction.WEST);
        }
        String terminal = "?";
        if (terminalHost != null && terminalHost.getPart(Direction.NORTH) instanceof appeng.parts.AEBasePart part) {
            terminal = "powered=" + part.isPowered() + " active=" + part.isActive();
        }
        return "[channels " + channels + ", terminal " + terminal + "]";
    }

    private static String emissiveQuads(Minecraft mc, BlockPos pos) {
        var state = mc.level.getBlockState(pos);
        var model = mc.getModelManager().getBlockStateModelSet().get(state);
        var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>();
        model.collectParts(mc.level, pos, state, net.minecraft.util.RandomSource.create(0), parts);
        int total = 0;
        int emissive = 0;
        for (var part : parts) {
            for (var side : new Direction[] { null, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST,
                    Direction.UP, Direction.DOWN }) {
                for (var quad : part.getQuads(side)) {
                    total++;
                    if (quad.materialInfo().lightEmission() > 0) {
                        emissive++;
                    }
                }
            }
        }
        return emissive + "/" + total;
    }

    private static void terminalNetwork(PlotBuilder plot) {
        plot.creativeEnergyCell("0 0 1");
        plot.cable("[0,1] 1 0", AEParts.GLASS_CABLE, AEColor.TRANSPARENT);
        plot.part("0 1 0", Direction.NORTH, AEParts.TERMINAL);
        plot.part("1 1 0", Direction.NORTH, AEParts.CRAFTING_TERMINAL);
        plot.cable("0 1 1", AEParts.GLASS_CABLE, AEColor.TRANSPARENT);
        plot.blockEntity("1 0 1", AEBlocks.DRIVE, drive -> {
            var itemCell = AEItems.ITEM_CELL_64K.stack();
            var items = StorageCells.getCellInventory(itemCell, null);
            var src = new BaseActionSource();
            var level = drive.getLevel();
            ItemLike[] itemList = { Items.DIAMOND, Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE,
                    Items.OAK_LOG, Items.COBBLESTONE, Items.GLASS, Items.LAPIS_LAZULI, Items.EMERALD,
                    Items.COPPER_INGOT, AEItems.CERTUS_QUARTZ_CRYSTAL, AEItems.FLUIX_CRYSTAL,
                    AEItems.SILICON, AEItems.LOGIC_PROCESSOR, AEItems.ITEM_CELL_1K, AEBlocks.CONTROLLER,
                    AEBlocks.DRIVE, AEBlocks.QUARTZ_GLASS };
            for (int i = 0; i < itemList.length; i++) {
                items.insert(AEItemKey.of(itemList[i]), (i + 1) * 37L, Actionable.MODULATE, src);
            }
            var pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
            pickaxe.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(Enchantments.EFFICIENCY), 5);
            items.insert(AEItemKey.of(pickaxe), 1, Actionable.MODULATE, src);

            var fluidCell = AEItems.FLUID_CELL_64K.stack();
            var fluids = StorageCells.getCellInventory(fluidCell, null);
            fluids.insert(AEFluidKey.of(Fluids.WATER), 16L * AEFluidKey.AMOUNT_BUCKET, Actionable.MODULATE, src);
            fluids.insert(AEFluidKey.of(Fluids.LAVA), 4L * AEFluidKey.AMOUNT_BUCKET, Actionable.MODULATE, src);

            var cells = drive.getInternalInventory();
            cells.addItems(itemCell);
            cells.addItems(fluidCell);
        });
    }

    /**
     * A real right click (client {@code useItemOn}) on the north face of the part at the given position.
     */
    private static void openPart(Shots shots, BlockPos relativePos) {
        var pos = shots.origin().offset(relativePos);
        shots.runOnClient(mc -> {
            var hit = new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.01),
                    Direction.NORTH, pos, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        });
    }

    private static void settleScreen(Shots shots) {
        // The cursor away from slots and buttons, so no hover highlights or tooltips
        shots.context().getInput().setCursorPos(0, 0);
        shots.context().waitTicks(20);
    }

    private static void closeScreen(Shots shots) {
        shots.runOnClient(mc -> {
            if (mc.player != null) {
                mc.player.closeContainer();
            }
        });
        shots.context().waitTicks(5);
    }

    /**
     * The AE2 guidebook (GuideME) opened on the ME drive page, which has a 3D scene.
     */
    static void guidebook(Shots shots) {
        var page = PageAnchor.page(Identifier.fromNamespaceAndPath("ae2", "items-blocks-machines/drive.md"));
        shots.runOnClient(mc -> GuidesCommon.openGuide(mc.player, GuideItem.GUIDE_ID, page));
        shots.context().waitFor(mc -> mc.gui.screen() != null
                && mc.gui.screen().getClass().getName().startsWith("guideme."));
        shots.context().getInput().setCursorPos(600, 20); // away from the navigation (opens on hover at the left edge) and links
        // Layout, item icons and the scene
        shots.context().waitTicks(40);
        shots.screenshot("guidebook_drive");
        shots.runOnClient(mc -> mc.gui.setScreen(null));
        shots.context().waitTicks(5);
    }

    /**
     * The spatial storage dimension: black custom skybox (biome attribute neoforge:custom_skybox, aliased to
     * ae2_shim:custom_skybox on Fabric) above a floor of AE2 blocks.
     */
    static void spatialSky(Shots shots) {
        var dimension = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("ae2",
                "spatial_storage"));
        shots.runOnServer(server -> {
            var level = server.getLevel(dimension);
            if (level == null) {
                throw new IllegalStateException("No spatial storage dimension " + dimension);
            }
            // The dimension has no sky light and no ambient light colour (pitch black like on NeoForge): light the
            // floor with glowstone
            for (int x = -6; x <= 6; x++) {
                for (int z = 0; z <= 12; z++) {
                    var state = (x % 3 == 0 && z % 3 == 0) ? Blocks.GLOWSTONE.defaultBlockState()
                            : ((x + z & 1) == 0 ? AEBlocks.SMOOTH_SKY_STONE_BLOCK : AEBlocks.QUARTZ_BLOCK).block()
                                    .defaultBlockState();
                    level.setBlockAndUpdate(new BlockPos(x, 63, z), state);
                }
            }
            level.setBlockAndUpdate(new BlockPos(0, 64, 4), AEBlocks.SPATIAL_PYLON.block().defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(0, 65, 4), Blocks.GLOWSTONE.defaultBlockState());
            var player = shots.serverPlayer(server);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(level, 0.5, 65, -2.5, java.util.Set.of(), 0, 10, true);
        });
        shots.context().waitFor(mc -> mc.level != null && mc.level.dimension().equals(dimension));
        shots.connection().waitForChunksRender();
        shots.context().waitTicks(20);
        var file = shots.screenshot("spatial_sky");

        // The custom skybox is pitch black (with a few sparkles); without it the sky would be vanilla's
        double dark = darkFractionOfTopRows(file, 0.15);
        shots.check("spatial_sky", dark > 0.9, String.format(java.util.Locale.ROOT,
                "%.1f %% of the sky (top 15 %% of the frame) is black", 100 * dark));

        shots.command("execute in minecraft:overworld run tp @a 0 " + (shots.origin().getY() + 1) + " 0");
        shots.context().waitFor(mc -> mc.level != null && mc.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD));
        shots.connection().waitForChunksRender();
    }

    private static double darkFractionOfTopRows(java.nio.file.Path file, double fraction) {
        try {
            var image = javax.imageio.ImageIO.read(file.toFile());
            int rows = (int) (image.getHeight() * fraction);
            int dark = 0;
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int rgb = image.getRGB(x, y);
                    if ((rgb >> 16 & 0xFF) < 40 && (rgb >> 8 & 0xFF) < 40 && (rgb & 0xFF) < 40) {
                        dark++;
                    }
                }
            }
            return dark / (double) (rows * image.getWidth());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /**
     * AE2's key bindings: the "place part on the opposite side" key (Ctrl, NeoForge's {@code InputEvent.Key},
     * synchronized to the server) and a hotkey bound to the portable item cell, which opens it from the inventory.
     */
    static void keyBindings(Shots shots) {
        shots.reset();
        // InputEvent.Key -> AppEngClient#ctrlEvent -> UpdateHoldingCtrlPacket
        shots.context().getInput().holdKey(InputConstants.KEY_LCONTROL);
        shots.context().waitTicks(5);
        boolean held = shots.computeOnServer(server -> shots.serverPlayer(server).getData(
                AEAttachmentTypes.HOLDING_CTRL));
        shots.context().getInput().releaseKey(InputConstants.KEY_LCONTROL);
        shots.context().waitTicks(5);
        boolean released = !shots.computeOnServer(server -> shots.serverPlayer(server).getData(
                AEAttachmentTypes.HOLDING_CTRL));
        shots.check("key_ctrl", held && released, "holding Ctrl is synchronized to the server (held " + held
                + ", released " + released + ")");

        // A hotkey bound to K opens the portable item cell in the inventory
        shots.runOnServer(server -> {
            var cell = filledCell(AEItems.PORTABLE_ITEM_CELL1K.stack(), AEItemKey.of(Items.DIAMOND), 42);
            shots.serverPlayer(server).getInventory().setItem(4, cell);
        });
        KeyMapping mapping = shots.computeOnClient(mc -> bindKey(mc, "key.ae2.portable_item_cell",
                InputConstants.KEY_K));
        shots.check("key_hotkey", mapping != null, "the portable item cell hotkey is registered");
        if (mapping == null) {
            return;
        }
        shots.context().getInput().pressKey(InputConstants.KEY_K);
        shots.context().waitFor(mc -> mc.gui.screen() instanceof MEStorageScreen<?>, 100);
        settleScreen(shots);
        shots.screenshot("hotkey_portable_cell");
        closeScreen(shots);
        shots.runOnClient(mc -> {
            mapping.setKey(InputConstants.UNKNOWN);
            KeyMapping.resetMapping();
        });
    }

    private static KeyMapping bindKey(Minecraft mc, String name, int key) {
        for (var mapping : mc.options.keyMappings) {
            if (mapping.getName().equals(name)) {
                mapping.setKey(InputConstants.Type.KEYBOARD.getOrCreate(key));
                KeyMapping.resetMapping();
                return mapping;
            }
        }
        return null;
    }
}
