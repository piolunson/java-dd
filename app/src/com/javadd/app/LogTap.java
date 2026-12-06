package com.javadd.app;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.function.Consumer;

/**
 * The engine reports through {@code System.out}/{@code System.err} (and slf4j, which writes to
 * stderr), so both streams are mirrored into the on-screen log.
 */
public final class LogTap {

    private static boolean installed;
    private static volatile Consumer<String> sink;

    private LogTap() {
    }

    public static void setSink(Consumer<String> consumer) {
        sink = consumer;
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;
        System.setOut(new PrintStream(new Tap(System.out), true));
        System.setErr(new PrintStream(new Tap(System.err), true));
    }

    private static void emit(String line) {
        Consumer<String> consumer = sink;
        if (consumer != null) {
            consumer.accept(line);
        }
    }

    private static final class Tap extends OutputStream {

        private final PrintStream mirror;
        private final StringBuilder line = new StringBuilder();

        Tap(PrintStream mirror) {
            this.mirror = mirror;
        }

        @Override
        public synchronized void write(int b) {
            mirror.write(b);
            if (b == '\n') {
                emit(line.toString());
                line.setLength(0);
            } else if (line.length() < 8192) {
                line.append((char) b);
            }
        }

        @Override
        public synchronized void write(byte[] bytes, int offset, int length) {
            for (int i = 0; i < length; i++) {
                write(bytes[offset + i]);
            }
        }

        @Override
        public synchronized void flush() {
            mirror.flush();
        }
    }
}
