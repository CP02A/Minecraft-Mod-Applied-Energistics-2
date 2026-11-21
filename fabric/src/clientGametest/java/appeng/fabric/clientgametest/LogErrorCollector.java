package appeng.fabric.clientgametest;

import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import net.fabricmc.api.ClientModInitializer;

/**
 * Collects every ERROR (or worse) log message from client initialization on, and the model/texture loading warnings
 * that name AE2, so the client game test can fail on them (missing models and textures, broken guidebook pages and
 * failed resource loading are only reported through the log).
 */
public final class LogErrorCollector implements ClientModInitializer {
    /**
     * Errors that are expected in this environment and unrelated to AE2.
     */
    private static final List<String> IGNORED = List.of(
            // The shims create NeoForge's static registries; nothing registers into these (vanilla logs empty registries)
            "Registry 'ae2_shim:entity_data_serializers' was empty after loading",
            "Registry 'guideme_shim:entity_data_serializers' was empty after loading",
            "Registry 'guideme_shim:attachment_types' was empty after loading",
            // Vanilla's default options in a fresh dev run directory
            "Illegal option value 0 for Anisotropic Filtering");
    /**
     * Loggers whose errors are expected in this environment: Realms can't authenticate the offline dev account.
     */
    private static final List<String> IGNORED_LOGGERS = List.of("com.mojang.realmsclient.");
    /**
     * Warnings that mean broken AE2 content when they mention AE2 (vanilla only warns about these).
     */
    private static final List<String> MODEL_WARNINGS = List.of(
            "Missing textures in model",
            "Missing block model",
            "Missing item model",
            "Unable to bake model",
            "Unable to load model",
            "Exception loading blockstate definition",
            "Failed to load model",
            "Unable to resolve texture",
            "missing model for variant",
            "Using missing texture");

    private static final List<String> ERRORS = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        var appender = new AbstractAppender("ae2_client_gametest_errors", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                var message = event.getMessage().getFormattedMessage();
                boolean error = event.getLevel().isMoreSpecificThan(Level.ERROR);
                boolean modelWarning = event.getLevel().isMoreSpecificThan(Level.WARN)
                        && message.contains("ae2")
                        && MODEL_WARNINGS.stream().anyMatch(message::contains);
                if (!error && !modelWarning) {
                    return;
                }
                if (IGNORED.stream().anyMatch(message::contains)
                        || IGNORED_LOGGERS.stream().anyMatch(event.getLoggerName()::startsWith)) {
                    return;
                }
                var thrown = event.getThrown();
                synchronized (ERRORS) {
                    ERRORS.add("[" + event.getLoggerName() + "] " + message + (thrown != null ? " (" + thrown + ")" : ""));
                }
            }
        };
        appender.start();
        ((Logger) LogManager.getRootLogger()).addAppender(appender);
    }

    /**
     * Returns the errors logged since the last call and forgets them, so each scene reports its own.
     */
    public static List<String> drain() {
        synchronized (ERRORS) {
            var result = List.copyOf(ERRORS);
            ERRORS.clear();
            return result;
        }
    }
}
