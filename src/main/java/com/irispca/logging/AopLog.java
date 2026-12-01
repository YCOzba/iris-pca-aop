package com.irispca.logging;

import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * java.util.logging için küçük yardımcı: mesajı {@link String#format} ile
 * biçimlendirir ve kayda bir "olay türü" (event) etiketi ekler. Etiket JSON
 * loglarında {@code event} alanı olarak görünür (enter, exit, error, timing...).
 */
public final class AopLog {

    private AopLog() {
    }

    public static void log(Logger logger, Level level, String event, String format, Object... args) {
        log(logger, level, event, null, format, args);
    }

    public static void log(Logger logger, Level level, String event, Throwable thrown,
                           String format, Object... args) {
        if (!logger.isLoggable(level)) {
            return; // seviye kapalıysa mesajı hiç biçimlendirme (performans)
        }
        LogRecord record = new LogRecord(level, args.length == 0 ? format : String.format(Locale.ROOT, format, args));
        record.setLoggerName(logger.getName());
        record.setParameters(new Object[]{event});
        record.setThrown(thrown);
        logger.log(record);
    }

    /** Kayda eklenmiş olay etiketini döndürür; yoksa "log". */
    static String eventOf(LogRecord record) {
        Object[] params = record.getParameters();
        if (params != null && params.length > 0 && params[0] instanceof String) {
            return (String) params[0];
        }
        return "log";
    }
}
