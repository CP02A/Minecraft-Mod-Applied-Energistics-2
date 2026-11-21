package appeng.fabric.clientgametest;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import javax.imageio.ImageIO;

/**
 * Checks a screenshot the way the other ports do (EnderIO {@code docs/testing.md}, "What fails a screenshot test"):
 * <ul>
 * <li>missing texture: at least 32 magenta pixels (red ~ blue, green below 1/8 of them, both bright);</li>
 * <li>blank frame: more than 98 % of the pixels have the same colour;</li>
 * <li>reference mismatch (only when {@code references/<name>.png} exists): more than 2 % of the pixels differ by more
 * than 32 in a colour channel. A diff image (differing pixels in red) is written to {@code diff/<name>.png}. Without a
 * reference the check only warns, so new scenes don't fail.</li>
 * </ul>
 */
final class ScreenshotChecker {
    static final int MISSING_TEXTURE_MIN_PIXELS = 32;
    static final double BLANK_FRACTION = 0.98;
    static final int CHANNEL_TOLERANCE = 32;
    static final double MAX_DIFF_FRACTION = 0.02;

    private final Path outputDir;
    private final Path referenceDir;
    private final boolean updateReferences;

    ScreenshotChecker(Path outputDir, Path referenceDir, boolean updateReferences) {
        this.outputDir = outputDir;
        this.referenceDir = referenceDir;
        this.updateReferences = updateReferences;
    }

    /**
     * @return the problems found (FAIL: ...), or warnings (WARN: ...)
     */
    List<String> check(String name, Path screenshot, boolean compare) throws IOException {
        var findings = new ArrayList<String>();
        var image = ImageIO.read(screenshot.toFile());
        if (image == null) {
            findings.add("FAIL: " + screenshot + " is not a readable PNG");
            return findings;
        }

        int w = image.getWidth(), h = image.getHeight();
        var counts = new HashMap<Integer, Integer>();
        int magenta = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = image.getRGB(x, y) & 0xFFFFFF;
                counts.merge(rgb, 1, Integer::sum);
                if (isMissingTextureMagenta(rgb)) {
                    magenta++;
                }
            }
        }
        int mostCommon = counts.values().stream().max(Integer::compare).orElse(0);
        if (mostCommon > BLANK_FRACTION * w * h) {
            findings.add(String.format(Locale.ROOT, "FAIL: blank frame (%.1f %% of the pixels have the same colour)",
                    100.0 * mostCommon / (w * h)));
        }
        if (magenta >= MISSING_TEXTURE_MIN_PIXELS) {
            findings.add("FAIL: missing textures (" + magenta + " magenta pixels)");
        }

        var reference = referenceDir == null ? null : referenceDir.resolve(name + ".png");
        if (!compare) {
            findings.add("INFO: not compared with a reference (differs between runs)");
        } else if (updateReferences && referenceDir != null) {
            Files.createDirectories(referenceDir);
            Files.copy(screenshot, reference, StandardCopyOption.REPLACE_EXISTING);
            findings.add("INFO: reference updated");
        } else if (reference == null || !Files.isRegularFile(reference)) {
            findings.add("WARN: no reference image " + name + ".png, not compared");
        } else {
            var expected = ImageIO.read(reference.toFile());
            if (expected.getWidth() != w || expected.getHeight() != h) {
                findings.add("FAIL: size " + w + "x" + h + " differs from the reference's " + expected.getWidth() + "x"
                        + expected.getHeight());
            } else {
                var diff = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                int differing = 0;
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int a = image.getRGB(x, y), b = expected.getRGB(x, y);
                        boolean differs = Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) > CHANNEL_TOLERANCE
                                || Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) > CHANNEL_TOLERANCE
                                || Math.abs((a & 0xFF) - (b & 0xFF)) > CHANNEL_TOLERANCE;
                        if (differs) {
                            differing++;
                            diff.setRGB(x, y, 0xFF0000);
                        } else {
                            // Dimmed grayscale of the screenshot as context
                            int gray = ((a >> 16 & 0xFF) + (a >> 8 & 0xFF) + (a & 0xFF)) / 12;
                            diff.setRGB(x, y, gray << 16 | gray << 8 | gray);
                        }
                    }
                }
                double fraction = differing / (double) (w * h);
                if (fraction > MAX_DIFF_FRACTION) {
                    var diffDir = outputDir.resolve("diff");
                    Files.createDirectories(diffDir);
                    ImageIO.write(diff, "png", diffDir.resolve(name + ".png").toFile());
                    findings.add(String.format(Locale.ROOT,
                            "FAIL: differs from the reference in %.2f %% of the pixels (max %.0f %%), see diff/%s.png",
                            100 * fraction, 100 * MAX_DIFF_FRACTION, name));
                } else {
                    findings.add(String.format(Locale.ROOT, "INFO: matches the reference (%.2f %% differ)",
                            100 * fraction));
                }
            }
        }
        return findings;
    }

    /**
     * The missing texture's magenta, also shaded and mip-mapped: red ~ blue, green far below both.
     */
    static boolean isMissingTextureMagenta(int rgb) {
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        return r > 100 && b > 100 && Math.abs(r - b) < 24 && g * 8 < Math.min(r, b);
    }
}
