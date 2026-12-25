package appeng.fabric.clientgametest;

import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

import appeng.server.testworld.Plot;
import appeng.server.testworld.PlotBuilder;

/**
 * What the scenes use: blocking calls from the test thread to the client and the integrated server, building AE2 test
 * plots, placing the camera, and taking and checking screenshots.
 */
final class Shots {
    /** Half the size of the area {@link #reset()} clears around the scene origin. */
    static final int RADIUS = 16;
    static final int HEIGHT = 16;

    private final ClientGameTestContext context;
    @Nullable
    private final TestServerContext server;
    @Nullable
    private final TestServerConnection connection;
    private final ScreenshotChecker checker;
    private final Path outputDir;
    private final AE2ScreenshotClientGameTest.Report report;
    private BlockPos origin;

    /**
     * @param server     the integrated or dedicated server the client is connected to, null for scenes without a world
     * @param connection the client's connection to it
     */
    Shots(ClientGameTestContext context, @Nullable TestServerContext server, @Nullable TestServerConnection connection,
            ScreenshotChecker checker, Path outputDir, AE2ScreenshotClientGameTest.Report report) {
        this.context = context;
        this.server = server;
        this.connection = connection;
        this.checker = checker;
        this.outputDir = outputDir;
        this.report = report;
    }

    ClientGameTestContext context() {
        return context;
    }

    TestServerContext server() {
        if (server == null) {
            throw new IllegalStateException("No world in this scene");
        }
        return server;
    }

    TestServerConnection connection() {
        if (connection == null) {
            throw new IllegalStateException("No world in this scene");
        }
        return connection;
    }

    /**
     * Fixed time and weather, no mobs, creative flight, no HUD. Remembers the ground at (0, 0) as the scene origin.
     */
    void prepareWorld() {
        for (var command : new String[] {
                "gamerule advance_time false",
                "gamerule advance_weather false",
                "gamerule spawn_mobs false",
                "gamerule show_advancement_messages false",
                "gamerule send_command_feedback false",
                "time set noon",
                "weather clear",
                "gamemode creative @a",
                "kill @e[type=!player]" }) {
            command(command);
        }
        origin = computeOnServer(server -> {
            var level = server.overworld();
            return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.ZERO);
        });
        context.runOnClient(mc -> {
            setHudHidden(mc, true);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        connection().waitForChunksRender();
    }

    /**
     * The ground at world (0, 0): the first block above the superflat floor.
     */
    BlockPos origin() {
        return origin;
    }

    void command(String command) {
        server().runCommand(command);
    }

    void runOnServer(Consumer<MinecraftServer> action) {
        server().runOnServer(action::accept);
    }

    <T> T computeOnServer(Function<MinecraftServer, T> action) {
        return server().computeOnServer(action::apply);
    }

    void runOnClient(Consumer<Minecraft> action) {
        context.runOnClient(action::accept);
    }

    <T> T computeOnClient(Function<Minecraft, T> action) {
        return context.computeOnClient(action::apply);
    }

    ServerPlayer serverPlayer(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    /**
     * Clears the scene area (all dimensions of the overworld scene area) and the player's inventory.
     */
    void reset() {
        runOnServer(server -> {
            var level = server.overworld();
            var from = origin.offset(-RADIUS, 0, -RADIUS);
            var to = origin.offset(RADIUS, HEIGHT, RADIUS);
            for (var pos : BlockPos.betweenClosed(from, to)) {
                if (!level.getBlockState(pos).isAir()) {
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
            serverPlayer(server).getInventory().clearContent();
        });
        context.waitTicks(2);
    }

    /**
     * Builds an AE2 test plot ({@link PlotBuilder}, like the plots in {@code appeng.server.testplots}) with its origin
     * at {@code origin().offset(offset)}.
     */
    void buildPlot(BlockPos offset, Consumer<PlotBuilder> builder) {
        runOnServer(server -> {
            var plot = new Plot(Identifier.fromNamespaceAndPath("ae2_client_gametest", "scene"));
            builder.accept(plot);
            ServerLevel level = server.overworld();
            plot.build(level, serverPlayer(server), origin.offset(offset));
        });
    }

    /**
     * Puts the player's eyes at the given position relative to the scene origin, flying, looking in the given
     * direction (yaw 0 = south/+z, 180 = north/-z; pitch positive = down).
     */
    void camera(double x, double y, double z, float yaw, float pitch) {
        runOnServer(server -> {
            var player = serverPlayer(server);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            double eyeHeight = player.getEyeHeight();
            player.teleportTo(server.overworld(), origin.getX() + x, origin.getY() + y - eyeHeight,
                    origin.getZ() + z, java.util.Set.of(), yaw, pitch, true);
        });
        context.waitTicks(3);
        connection().waitForChunksRender();
    }

    void hud(boolean visible) {
        runOnClient(mc -> setHudHidden(mc, !visible));
    }

    private static void setHudHidden(Minecraft mc, boolean hidden) {
        if (mc.gui.hud.isHidden() != hidden) {
            mc.gui.hud.toggle();
        }
    }

    /**
     * Takes a screenshot into {@code screenshots/ae2/<name>.png} and checks it ({@link ScreenshotChecker}).
     */
    Path screenshot(String name) {
        return screenshot(name, true);
    }

    /**
     * @param compare false for frames that differ between runs (e.g. the title screen's panorama and splash text):
     *                only the blank frame and missing texture checks apply
     */
    Path screenshot(String name, boolean compare) {
        runOnClient(mc -> mc.gui.toastManager().clear());
        context.waitTicks(5);
        var file = context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix()
                .withDestinationDir(outputDir));
        try {
            for (var finding : checker.check(name, file, compare)) {
                report.add(name, finding);
            }
        } catch (IOException e) {
            report.add(name, "FAIL: could not check " + file + ": " + e);
        }
        return file;
    }

    void check(String subject, boolean passed, String message) {
        report.add(subject, (passed ? "INFO: OK: " : "FAIL: ") + message);
    }
}
