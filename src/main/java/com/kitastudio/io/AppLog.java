package com.kitastudio.io;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * The program's log, through java.util.logging (which the engine already uses): each run writes a file in the
 * per-user data folder, the last few runs are kept, and recent lines stay in memory for the Logs window.
 */
public final class AppLog {

    // Files kept: this run's (kita-studio-0.log) and the two before it.
    private static final int FILES = 3;
    private static final int FILE_LIMIT_BYTES = 2 * 1024 * 1024;
    private static final int KEPT_LINES = 1000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final Logger OWN = Logger.getLogger("com.kitastudio");

    private static final Deque<String> RECENT = new ArrayDeque<>();
    // jME's class that runs enqueued tasks. Held here: the logging system keeps loggers only weakly, and a
    // collected logger would lose the handler added to it.
    private static final Logger ENGINE_TASKS = Logger.getLogger("com.jme3.app.AppTask");
    // Kept in a field, or the logging system forgets its level. dbus-java reports every connection at INFO.
    private static final Logger DBUS = Logger.getLogger("org.freedesktop.dbus");
    private static volatile boolean debug;
    private static volatile boolean started;
    // Told about errors no code caught, on the thread they happened on; null until the studio sets one.
    private static volatile Consumer<Throwable> onUncaught;

    private AppLog() {
    }

    /** Call once, first thing in main. {@code debug} logs Kita Studio's own details too. */
    public static synchronized void start(boolean debugMode) {
        if (started) {
            return;
        }
        started = true;
        debug = debugMode;
        Formatter format = new LineFormat();
        Logger root = Logger.getLogger("");
        for (Handler handler : root.getHandlers()) {
            handler.setFormatter(format);
        }
        root.addHandler(new RecentLines(format));
        try {
            Files.createDirectories(folder());
            FileHandler file = new FileHandler(folder().resolve("kita-studio-%g.log").toString(),
                    FILE_LIMIT_BYTES, FILES, false);
            file.setEncoding("UTF-8");
            file.setFormatter(format);
            root.addHandler(file);
        } catch (IOException e) {
            // Still logs to the console and the Logs window.
            OWN.log(Level.WARNING, "Could not open the log file in " + folder(), e);
        }
        Level own = debugMode ? Level.FINE : Level.INFO;
        OWN.setLevel(own);
        DBUS.setLevel(Level.WARNING);
        for (Handler handler : root.getHandlers()) {
            handler.setLevel(Level.FINE);
        }
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            OWN.log(Level.SEVERE, "Uncaught error on thread " + thread.getName(), error);
            tellListener(error);
        });
        // The engine catches errors in tasks handed to it with enqueue (most file and save results), logs them and
        // carries on; without this the user would never hear of them.
        ENGINE_TASKS.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getLevel().intValue() >= Level.SEVERE.intValue() && record.getThrown() != null) {
                    tellListener(record.getThrown());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
    }

    private static void tellListener(Throwable error) {
        Consumer<Throwable> listener = onUncaught;
        if (listener != null) {
            listener.accept(error);
        }
    }

    public static boolean isDebug() {
        return debug;
    }

    /** Takes effect at once: debug mode also logs Kita Studio's own details. */
    public static void setDebug(boolean on) {
        debug = on;
        OWN.setLevel(on ? Level.FINE : Level.INFO);
    }

    /** Where the log files are; the folder may not exist if it could not be made. */
    public static Path folder() {
        return LookLibrary.userDataFolder().resolve("logs");
    }

    /** This run's log file. */
    public static Path currentFile() {
        return folder().resolve("kita-studio-0.log");
    }

    /** The most recent lines, oldest first. */
    public static synchronized List<String> recentLines() {
        return new ArrayList<>(RECENT);
    }

    /** Pass null to stop listening. The listener runs on the failing thread. */
    public static void setUncaughtListener(Consumer<Throwable> listener) {
        onUncaught = listener;
    }

    /** The error and its causes, as a stack trace. */
    public static String describe(Throwable error) {
        StringWriter text = new StringWriter();
        error.printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    private static synchronized void remember(String line) {
        RECENT.addLast(line);
        while (RECENT.size() > KEPT_LINES) {
            RECENT.removeFirst();
        }
    }

    // "14:05:31.207 WARNING [SceneSave] com.kitastudio.ui.Workspace: Could not save: ...", then any stack trace.
    private static final class LineFormat extends Formatter {
        @Override
        public String format(LogRecord record) {
            StringBuilder line = new StringBuilder();
            line.append(LocalTime.ofInstant(Instant.ofEpochMilli(record.getMillis()), ZoneId.systemDefault())
                    .format(TIME));
            line.append(' ').append(record.getLevel().getName());
            line.append(" [").append(Thread.currentThread().getName()).append("] ");
            line.append(record.getLoggerName()).append(": ").append(formatMessage(record)).append('\n');
            if (record.getThrown() != null) {
                line.append(describe(record.getThrown()));
            }
            return line.toString();
        }
    }

    private static final class RecentLines extends Handler {
        RecentLines(Formatter format) {
            setFormatter(format);
        }

        @Override
        public void publish(LogRecord record) {
            if (isLoggable(record)) {
                remember(getFormatter().format(record).stripTrailing());
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }
}
