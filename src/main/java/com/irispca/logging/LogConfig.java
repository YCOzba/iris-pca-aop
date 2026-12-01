package com.irispca.logging;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.StreamHandler;

/**
 * Merkezi log yapılandırması (java.util.logging).
 *
 * <pre>
 * Hedef             Seviye    Amaç
 * ----------------  --------  -----------------------------------------------------
 * Konsol            INFO      Çalışırken akışı canlı izlemek (renkli)
 * logs/app.log      DEBUG     Tüm ayrıntılar; 1 MB'da döner (5 yedek tutulur)
 * logs/errors.log   WARNING   Yalnızca uyarı ve hatalar, stack trace dahil
 * logs/app.jsonl    DEBUG     Her satır bir JSON nesnesi; analiz/araç dostu
 * </pre>
 *
 * Her kayda o çalıştırmaya özgü bir {@code run_id} eklenir; böylece farklı
 * çalıştırmaların logları birbirinden ayrılabilir.
 */
public final class LogConfig {

    public static final String ROOT_LOGGER = "iris";
    private static final long MAX_BYTES = 1024 * 1024;
    private static final int BACKUPS = 5;

    private LogConfig() {
    }

    /**
     * Log hedeflerini kurar.
     *
     * @param logDir  log klasörü
     * @param verbose true ise konsolda DEBUG seviyesi de gösterilir
     * @return bu çalıştırmanın kimliği (run_id)
     */
    public static String setup(Path logDir, boolean verbose) throws IOException {
        return setup(logDir, verbose, true);
    }

    /**
     * @param console false ise yalnızca dosyalara yazılır (ör. benchmark sırasında)
     */
    public static String setup(Path logDir, boolean verbose, boolean console) throws IOException {
        String runId = UUID.randomUUID().toString().substring(0, 8);
        Logger root = Logger.getLogger(ROOT_LOGGER);
        shutdown();
        root.setUseParentHandlers(false);
        root.setLevel(Level.FINE);

        if (console) {
            root.addHandler(new StdoutHandler(new LogFormats.ConsoleFormatter(colorsSupported()),
                    verbose ? Level.FINE : Level.INFO));
        }
        root.addHandler(new RotatingFileHandler(logDir.resolve("app.log"), MAX_BYTES, BACKUPS,
                new LogFormats.FileFormatter(runId), Level.FINE));
        root.addHandler(new RotatingFileHandler(logDir.resolve("errors.log"), MAX_BYTES, BACKUPS,
                new LogFormats.FileFormatter(runId), Level.WARNING));
        root.addHandler(new RotatingFileHandler(logDir.resolve("app.jsonl"), MAX_BYTES, BACKUPS,
                new LogFormats.JsonLinesFormatter(runId), Level.FINE));
        return runId;
    }

    /** Tüm hedefleri kapatır (dosyalar diske yazılır). */
    public static void shutdown() {
        Logger root = Logger.getLogger(ROOT_LOGGER);
        for (Handler handler : root.getHandlers()) {
            handler.close();
            root.removeHandler(handler);
        }
    }

    /** ANSI renkleri yalnızca destekleyen terminallerde açılır (NO_COLOR ile kapatılabilir). */
    private static boolean colorsSupported() {
        if (System.getenv("NO_COLOR") != null) {
            return false;
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        return !windows || System.getenv("WT_SESSION") != null
                || "JetBrains-JediTerm".equals(System.getenv("TERMINAL_EMULATOR"))
                || "vscode".equals(System.getenv("TERM_PROGRAM"));
    }

    /** System.out'a yazan, her kayıttan sonra hemen boşaltan konsol hedefi. */
    private static final class StdoutHandler extends StreamHandler {
        StdoutHandler(java.util.logging.Formatter formatter, Level level) {
            super(new PrintStream(System.out, true), formatter);
            setLevel(level);
            // Konsolun kendi karakter kodlamasını kullan (Windows'ta Türkçe karakterler bozulmasın).
            String encoding = System.getProperty("stdout.encoding", System.getProperty("sun.stdout.encoding"));
            if (encoding != null) {
                try {
                    setEncoding(encoding);
                } catch (java.io.UnsupportedEncodingException ignored) {
                    // varsayılan kodlama kullanılır
                }
            }
        }

        @Override
        public synchronized void publish(LogRecord record) {
            super.publish(record);
            flush();
        }

        @Override
        public synchronized void close() {
            flush(); // System.out'u kapatma
        }
    }
}
