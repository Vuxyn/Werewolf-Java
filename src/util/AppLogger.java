package util;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

public final class AppLogger {

    private static final String ROOT_NAMESPACE = "werewolf";
    private static final String LOG_FILE_PROPERTY = "werewolf.log.file";
    private static final String LOG_LEVEL_PROPERTY = "werewolf.log.level";
    private static final DateTimeFormatter TIME_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private static volatile boolean initialized;

    private AppLogger() {
    }

    public static Logger getLogger(Class<?> owner) {
        ensureInitialized();
        String name = owner == null ? ROOT_NAMESPACE : ROOT_NAMESPACE + "." + owner.getName();
        return Logger.getLogger(name);
    }

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (AppLogger.class) {
            if (initialized) {
                return;
            }
            Logger root = Logger.getLogger(ROOT_NAMESPACE);
            root.setUseParentHandlers(false);

            Level level = parseLevel(System.getProperty(LOG_LEVEL_PROPERTY), Level.INFO);
            root.setLevel(level);

            for (Handler existing : root.getHandlers()) {
                root.removeHandler(existing);
            }

            SingleLineFormatter formatter = new SingleLineFormatter();
            ConsoleHandler consoleHandler = new ConsoleHandler();
            consoleHandler.setLevel(level);
            consoleHandler.setFormatter(formatter);
            root.addHandler(consoleHandler);

            String logFile = System.getProperty(LOG_FILE_PROPERTY);
            if (logFile != null && !logFile.trim().isEmpty()) {
                try {
                    FileHandler fileHandler = new FileHandler(logFile.trim(), 2 * 1024 * 1024, 3, true);
                    fileHandler.setLevel(level);
                    fileHandler.setFormatter(formatter);
                    root.addHandler(fileHandler);
                } catch (IOException e) {
                    consoleHandler.publish(new LogRecord(
                        Level.WARNING,
                        "Gagal membuka file log " + logFile + ": " + e.getMessage()
                    ));
                }
            }
            initialized = true;
        }
    }

    private static Level parseLevel(String raw, Level fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Level.parse(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static final class SingleLineFormatter extends Formatter {
        @Override
        public String format(LogRecord record) {
            String timestamp = TIME_FORMAT.format(Instant.ofEpochMilli(record.getMillis()));
            String loggerName = record.getLoggerName();
            if (loggerName != null && loggerName.startsWith(ROOT_NAMESPACE + ".")) {
                loggerName = loggerName.substring(ROOT_NAMESPACE.length() + 1);
            }
            StringBuilder sb = new StringBuilder();
            sb.append('[').append(timestamp).append("] ");
            sb.append('[').append(record.getLevel().getName()).append("] ");
            sb.append('[').append(loggerName == null ? ROOT_NAMESPACE : loggerName).append("] ");
            sb.append(formatMessage(record)).append(System.lineSeparator());

            Throwable thrown = record.getThrown();
            if (thrown != null) {
                StringWriter sw = new StringWriter();
                thrown.printStackTrace(new PrintWriter(sw));
                sb.append(sw);
            }
            return sb.toString();
        }
    }
}
