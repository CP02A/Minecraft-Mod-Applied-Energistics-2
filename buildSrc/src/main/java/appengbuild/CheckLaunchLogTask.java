package appengbuild;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/**
 * Checks the log of a compat launch (a dev server started together with other mods, see docs/testing.md, "Compat
 * launches"). Same rules as Ender IO's launch log check:
 * <ul>
 * <li>problem: the server never logged {@link #getStartedMarker()} (crash, hang, missing dependency);</li>
 * <li>problem: a crash report or an uncaught exception in main, whoever caused it;</li>
 * <li>problem: an ERROR/FATAL entry that mentions one of {@link #getOwnIds()} (also in its stack trace);</li>
 * <li>problem: a WARN entry about mixins, duplicates, registries or conflicts that mentions one of the ids;</li>
 * <li>finding (reported only): every other ERROR/FATAL entry and mixin/duplicate/registry/conflict WARN entry.</li>
 * </ul>
 * The report also lists the mods Fabric Loader loaded and the extra mods of the run.
 */
@DisableCachingByDefault(because = "Reads the log of the run that just finished")
public abstract class CheckLaunchLogTask extends DefaultTask {
    private static final Pattern HEADER = Pattern
            .compile("^\\[[^\\]]*\\] \\[[^\\]]*/(TRACE|DEBUG|INFO|WARN|WARNING|ERROR|FATAL)\\]");
    private static final Pattern INTERESTING_WARN = Pattern.compile(
            "(?i)mixin|inject|duplicate|already registered|registry|conflict|overwrit|redirect|split package");
    private static final List<String> CRASH = List.of("---- Minecraft Crash Report ----",
            "Exception in thread \"main\"", "Failed to start the minecraft server", "Incompatible mods found!");
    private static final Pattern LOADING_MODS = Pattern.compile("Loading \\d+ mods:");
    private static final Pattern MOD_LINE = Pattern.compile("^\\s+(?:\\||-|\\\\).*");

    public CheckLaunchLogTask() {
        setGroup("verification");
        setDescription("Checks a compat launch log for crashes, AE2 errors and mixin, duplicate or registry warnings.");
        getOutputs().upToDateWhen(t -> false);
        getExtraMods().convention(List.of());
        getKnownFindings().convention(List.of());
    }

    /**
     * Regular expressions for entries that involve AE2 but are known to be harmless; they are listed as findings
     * instead of problems.
     */
    @Input
    public abstract ListProperty<String> getKnownFindings();

    /** The run's logs/latest.log. Not an input file: the task must run after every launch. */
    @Internal
    public abstract RegularFileProperty getLogFile();

    /** Mod ids, packages and mixin config names that make an entry "ours". */
    @Input
    public abstract ListProperty<String> getOwnIds();

    /** A log line the server prints once it has started. */
    @Input
    public abstract Property<String> getStartedMarker();

    /** The compat mods of the run (for the report). */
    @Input
    public abstract ListProperty<String> getExtraMods();

    @OutputFile
    public abstract RegularFileProperty getReportFile();

    @TaskAction
    public void check() throws IOException {
        var log = getLogFile().get().getAsFile();
        var out = getReportFile().get().getAsFile();
        out.getParentFile().mkdirs();
        if (!log.isFile()) {
            Files.writeString(out.toPath(), "RESULT: FAIL\nNo launch log at " + log + " (did the run start?)\n");
            throw new GradleException("No launch log at " + log + " (did the run start?)");
        }

        var lines = Files.readAllLines(log.toPath(), StandardCharsets.UTF_8);
        var own = getOwnIds().get().stream()
                .map(id -> Pattern.compile("(?i)(^|[^a-z0-9_])" + Pattern.quote(id) + "([^a-z0-9_]|$)"))
                .toList();
        var marker = getStartedMarker().get();
        var known = getKnownFindings().get().stream().map(Pattern::compile).toList();

        List<String> problems = new ArrayList<>();
        List<String> findings = new ArrayList<>();
        List<String> loadedMods = new ArrayList<>();
        boolean started = false;
        int entries = 0;
        boolean inModList = false;

        List<String> entry = new ArrayList<>();
        String level = null;
        for (int i = 0; i <= lines.size(); i++) {
            String line = i < lines.size() ? lines.get(i) : null;
            Matcher header = line == null ? null : HEADER.matcher(line);
            boolean isHeader = header != null && header.find();
            if (line == null || isHeader) {
                if (!entry.isEmpty()) {
                    entries++;
                    classify(entry, level, own, known, problems, findings);
                    entry.clear();
                }
                if (line == null) {
                    break;
                }
                level = header.group(1);
                entry.add(line);
                inModList = LOADING_MODS.matcher(line).find();
            } else if (!entry.isEmpty()) {
                entry.add(line);
                if (inModList && MOD_LINE.matcher(line).matches()) {
                    loadedMods.add(line.stripTrailing());
                }
            } else if (CRASH.stream().anyMatch(line::contains)) {
                problems.add(line);
            }
            if (line.contains(marker)) {
                started = true;
            }
        }
        if (!started) {
            problems.add(0, "The server did not reach \"" + marker + "\" (crash, hang or missing dependency; see the log).");
        }

        var report = new StringBuilder();
        report.append("RESULT: ").append(problems.isEmpty() ? "PASS" : "FAIL").append('\n');
        report.append("Log: ").append(log).append('\n');
        report.append("Entries: ").append(entries).append(", started: ").append(started).append('\n');
        report.append('\n');
        report.append("EXTRA MODS OF THIS RUN (").append(getExtraMods().get().size()).append(")\n");
        getExtraMods().get().forEach(m -> report.append("  ").append(m).append('\n'));
        report.append('\n');
        report.append("LOADED MODS (Fabric Loader's list)\n");
        loadedMods.forEach(m -> report.append(m).append('\n'));
        report.append('\n');
        report.append("PROBLEMS (").append(problems.size())
                .append("): crashes, errors or mixin/duplicate/registry warnings that involve ")
                .append(getOwnIds().get()).append('\n');
        problems.forEach(p -> report.append(p).append("\n\n"));
        report.append("FINDINGS (").append(findings.size())
                .append("): other mods' errors and mixin/duplicate/registry warnings\n");
        findings.forEach(f -> report.append(f).append("\n\n"));
        Files.writeString(out.toPath(), report.toString(), StandardCharsets.UTF_8);

        getLogger().lifecycle("Launch log: {} problem(s), {} finding(s) from other mods, {} mods loaded. Report: {}",
                problems.size(), findings.size(), loadedMods.size(), out);
        if (!problems.isEmpty()) {
            throw new GradleException("Compat launch failed:\n"
                    + String.join("\n\n", problems.subList(0, Math.min(10, problems.size()))) + "\n\nReport: " + out);
        }
    }

    private static void classify(List<String> entry, String level, List<Pattern> own, List<Pattern> known,
            List<String> problems, List<String> findings) {
        String text = String.join("\n", entry);
        String shown = String.join("\n", entry.subList(0, Math.min(12, entry.size())))
                + (entry.size() > 12 ? "\n    ... (" + (entry.size() - 12) + " more lines)" : "");
        boolean involvesUs = own.stream().anyMatch(p -> p.matcher(text).find())
                && known.stream().noneMatch(p -> p.matcher(entry.get(0)).find());
        String lvl = level == null ? "" : level.toUpperCase(Locale.ROOT);
        if (CRASH.stream().anyMatch(text::contains)) {
            problems.add(shown);
        } else if (lvl.equals("ERROR") || lvl.equals("FATAL")) {
            (involvesUs ? problems : findings).add(shown);
        } else if ((lvl.equals("WARN") || lvl.equals("WARNING")) && INTERESTING_WARN.matcher(entry.get(0)).find()) {
            (involvesUs ? problems : findings).add(shown);
        }
    }
}
