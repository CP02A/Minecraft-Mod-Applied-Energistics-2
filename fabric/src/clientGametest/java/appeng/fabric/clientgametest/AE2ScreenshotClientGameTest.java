package appeng.fabric.clientgametest;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * AE2's Fabric client game tests: boots a client, takes a screenshot of the title screen, creates a superflat world
 * and runs the scenes of {@link Scenes} in it. Every screenshot is checked by {@link ScreenshotChecker} (not blank, no
 * missing textures, matches {@code src/clientGametest/references/<name>.png} within 2 %), and errors logged during a
 * scene (missing models/textures, exceptions) fail it.
 * <p>
 * Run with {@code ./gradlew :fabric:runClientGametest}; output in {@code fabric/runs/clientGametest/screenshots/ae2}
 * ({@code report.txt}, {@code diff/}). {@code -PscreenshotTests=a,b} runs a subset of the scenes,
 * {@code -PupdateScreenshotReferences} rewrites the references.
 */
public class AE2ScreenshotClientGameTest implements FabricClientGameTest {
    private static final Logger LOG = LogUtils.getLogger();

    @Override
    public void runTest(ClientGameTestContext context) {
        Path outputDir = FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve("ae2");
        String references = System.getProperty("ae2.screenshots.references");
        var checker = new ScreenshotChecker(outputDir,
                references == null || references.isBlank() ? null : Path.of(references),
                Boolean.getBoolean("ae2.screenshots.update_references"));
        var report = new Report();
        var scenes = select(System.getProperty("ae2.screenshots.filter", ""));

        try {
            if (Files.isDirectory(outputDir)) {
                try (var files = Files.walk(outputDir)) {
                    for (var file : files.sorted(java.util.Comparator.reverseOrder()).toList()) {
                        Files.delete(file);
                    }
                }
            }
            Files.createDirectories(outputDir);
        } catch (IOException e) {
            throw new AssertionError("Could not prepare " + outputDir, e);
        }

        // Errors during startup (mod loading, resource reload) belong to the title screen scene
        context.waitForScreen(TitleScreen.class);
        var shots = new Shots(context, null, null, checker, outputDir, report);
        runScene(shots, report, "title_screen", () -> Scenes.titleScreen(shots));

        if (Boolean.getBoolean("ae2.screenshots.dedicated")) {
            // The same scenes on a dedicated server (real network connection: packets are serialized)
            try (TestDedicatedServerContext server = context.worldBuilder().setUseConsistentSettings(true)
                    .createServer();
                    TestDedicatedServerConnection connection = server.connect()) {
                runScenes(new Shots(context, server, connection, checker, outputDir, report), report, scenes);
            }
        } else {
            try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true).create()) {
                runScenes(new Shots(context, world.getServer(), world.getConnection(), checker, outputDir, report),
                        report, scenes);
            }
        }

        report.write(outputDir.resolve("report.txt"));
        if (report.failed()) {
            throw new AssertionError("AE2 client game tests failed:\n" + report.failures()
                    + "\nsee " + outputDir.resolve("report.txt"));
        }
    }

    private static void runScenes(Shots worldShots, Report report, List<Scenes.Scene> scenes) {
        runScene(worldShots, report, "world_load", () -> worldShots.prepareWorld());
        for (var scene : scenes) {
            runScene(worldShots, report, scene.name(), () -> scene.run(worldShots));
        }
        recover(worldShots);
    }

    private static void runScene(Shots shots, Report report, String name, Runnable scene) {
        LOG.info("[ae2 client gametest] Running scene {}", name);
        try {
            scene.run();
        } catch (Throwable t) {
            report.add(name, "FAIL: scene failed: " + stackTrace(t));
            recover(shots);
        }
        for (var error : LogErrorCollector.drain()) {
            report.add(name, "FAIL: logged: " + error);
        }
    }

    private static void recover(Shots shots) {
        try {
            shots.context().runOnClient(mc -> {
                if (mc.player != null && mc.gui.screen() instanceof AbstractContainerScreen<?>) {
                    mc.player.closeContainer();
                } else if (mc.player != null && mc.gui.screen() != null) {
                    mc.gui.setScreen(null);
                }
            });
            shots.context().waitTicks(5);
        } catch (Throwable t) {
            LOG.error("[ae2 client gametest] Could not recover after a scene", t);
        }
    }

    static List<Scenes.Scene> select(String filter) {
        if (filter.isBlank() || filter.strip().equalsIgnoreCase("all")) {
            return Scenes.ALL;
        }
        Set<String> names = Arrays.stream(filter.split(",")).map(s -> s.strip().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        var selected = Scenes.ALL.stream().filter(s -> names.contains(s.name())).toList();
        if (selected.size() != names.size()) {
            throw new IllegalArgumentException("Unknown scene in '" + filter + "', known: "
                    + Scenes.ALL.stream().map(Scenes.Scene::name).toList());
        }
        return selected;
    }

    private static String stackTrace(Throwable t) {
        var writer = new StringWriter();
        t.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }

    /**
     * Findings per scene/screenshot: lines starting with FAIL fail the run.
     */
    static final class Report {
        private final List<String> lines = new ArrayList<>();

        synchronized void add(String subject, String finding) {
            var line = subject + ": " + finding;
            lines.add(line);
            if (finding.startsWith("FAIL")) {
                // Not ERROR: LogErrorCollector would collect it again
                LOG.warn("[ae2 client gametest] {}", line);
            } else {
                LOG.info("[ae2 client gametest] {}", line);
            }
        }

        synchronized boolean failed() {
            return lines.stream().anyMatch(l -> l.contains(": FAIL"));
        }

        synchronized String failures() {
            return lines.stream().filter(l -> l.contains(": FAIL")).collect(Collectors.joining("\n"));
        }

        synchronized void write(Path file) {
            var result = new ArrayList<String>();
            result.add(failed() ? "FAILED" : "PASSED");
            result.addAll(lines);
            try {
                Files.write(file, result, StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new AssertionError("Could not write " + file, e);
            }
        }
    }
}
