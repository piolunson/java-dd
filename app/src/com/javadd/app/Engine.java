package com.javadd.app;

import com.javadeobfuscator.deobfuscator.Deobfuscator;
import com.javadeobfuscator.deobfuscator.config.Configuration;
import com.javadeobfuscator.deobfuscator.config.TransformerConfig;
import com.javadeobfuscator.deobfuscator.transformers.Transformer;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Thin bridge between the Android UI and the Java deobfuscator engine.
 *
 * <p>The engine is recursive and stack hungry (upstream asks for {@code -Xss128m}), so every run
 * happens on a dedicated thread with a 64 MiB stack instead of the UI thread.</p>
 */
public final class Engine {

    public interface Listener {
        void log(String message);

        void done(boolean success, String summary);
    }

    private Engine() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void start(final File input, final File output, final List<File> libraries,
                             final boolean detect, final List<String> transformers,
                             final Listener listener) {
        Thread worker = new Thread(null, () -> {
            boolean success = false;
            String summary;
            try {
                Configuration configuration = new Configuration();
                configuration.setInput(input);
                configuration.setPath(libraries);
                configuration.setDetect(detect);
                configuration.setVerify(false);
                configuration.setSmartRedo(false);

                if (!detect) {
                    configuration.setOutput(output);
                    List<TransformerConfig> configs = new ArrayList<>();
                    for (String name : transformers) {
                        Class<?> type = Class.forName(name);
                        configs.add(TransformerConfig.configFor((Class<? extends Transformer>) type));
                    }
                    configuration.setTransformers(configs);
                }

                listener.log("Loading " + input.getName() + " (" + input.length() + " bytes)");
                new Deobfuscator(configuration).start();
                success = true;
                summary = detect
                        ? "Detection complete"
                        : "Wrote " + output.getName() + " (" + output.length() + " bytes)";
            } catch (Throwable t) {
                summary = "Failed: " + t.getClass().getName()
                        + (t.getMessage() == null ? "" : ": " + t.getMessage());
                listener.log(summary);
                for (StackTraceElement element : t.getStackTrace()) {
                    listener.log("    at " + element);
                }
            }
            listener.done(success, summary);
        }, "java-dd-worker", 64L * 1024 * 1024);
        worker.setDaemon(true);
        worker.start();
    }
}
