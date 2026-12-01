package com.irispca.logging;

import com.irispca.aop.CallContext;
import com.irispca.aop.JoinPoint;
import com.irispca.report.Json;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;

/**
 * Üç log hedefinin biçimlendiricileri (Strategy deseni: her hedef kendi
 * {@link Formatter} alt sınıfını kullanır).
 */
final class LogFormats {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
            .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private LogFormats() {
    }

    /** java.util.logging seviyelerini yaygın adlara çevirir. */
    static String levelName(Level level) {
        if (level.intValue() >= Level.SEVERE.intValue()) {
            return "ERROR";
        }
        if (level.intValue() >= Level.WARNING.intValue()) {
            return "WARNING";
        }
        if (level.intValue() >= Level.INFO.intValue()) {
            return "INFO";
        }
        return "DEBUG";
    }

    static String stackTrace(Throwable thrown) {
        StringWriter sw = new StringWriter();
        thrown.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    /** O anda çalışan AOP çağrısının kimliği (yoksa "-"). */
    static String callId() {
        JoinPoint jp = CallContext.current();
        return jp == null ? "-" : String.valueOf(jp.getCallId());
    }

    static String method() {
        JoinPoint jp = CallContext.current();
        return jp == null ? "-" : jp.getQualifiedName();
    }

    /** Dosya formatı: zaman | seviye | logger | run/call | mesaj (+ stack trace). */
    static final class FileFormatter extends Formatter {
        private final String runId;

        FileFormatter(String runId) {
            this.runId = runId;
        }

        @Override
        public String format(LogRecord record) {
            String line = String.format("%s | %-7s | %-15s | run=%s call=%-4s | %s%n",
                    FULL.format(record.getInstant()), levelName(record.getLevel()), record.getLoggerName(),
                    runId, callId(), record.getMessage());
            return record.getThrown() == null ? line : line + stackTrace(record.getThrown());
        }
    }

    /** Konsol formatı: kısa, renkli; stack trace yerine dosyaya yönlendirme notu. */
    static final class ConsoleFormatter extends Formatter {
        private static final String RESET = "\u001B[0m";
        private final boolean colors;

        ConsoleFormatter(boolean colors) {
            this.colors = colors;
        }

        @Override
        public String format(LogRecord record) {
            String level = levelName(record.getLevel());
            String message = record.getMessage();
            if (record.getThrown() != null) {
                message += "  (ayrıntılı hata kaydı: logs/errors.log)";
            }
            String text = String.format("%s %-7s %s", SHORT.format(record.getInstant()), level, message);
            return (colors ? color(level) + text + RESET : text) + System.lineSeparator();
        }

        private static String color(String level) {
            switch (level) {
                case "ERROR":
                    return "\u001B[31;1m"; // kırmızı
                case "WARNING":
                    return "\u001B[33m";   // sarı
                case "DEBUG":
                    return "\u001B[90m";   // gri
                default:
                    return "\u001B[36m";   // camgöbeği
            }
        }
    }

    /** JSON Lines: her satır bağımsız bir JSON nesnesi (makineyle analiz için). */
    static final class JsonLinesFormatter extends Formatter {
        private final String runId;

        JsonLinesFormatter(String runId) {
            this.runId = runId;
        }

        @Override
        public String format(LogRecord record) {
            StringBuilder sb = new StringBuilder("{");
            field(sb, "time", Instant.ofEpochMilli(record.getMillis()).toString()).append(',');
            field(sb, "level", levelName(record.getLevel())).append(',');
            field(sb, "logger", record.getLoggerName()).append(',');
            field(sb, "run_id", runId).append(',');
            field(sb, "call_id", callId()).append(',');
            field(sb, "method", method()).append(',');
            field(sb, "event", AopLog.eventOf(record)).append(',');
            field(sb, "thread", Thread.currentThread().getName()).append(',');
            field(sb, "message", record.getMessage());
            if (record.getThrown() != null) {
                sb.append(',');
                field(sb, "exception", record.getThrown().toString());
            }
            return sb.append('}').append(System.lineSeparator()).toString();
        }

        private static StringBuilder field(StringBuilder sb, String key, String value) {
            return sb.append(Json.quote(key)).append(':').append(Json.quote(value == null ? "" : value));
        }

        @Override
        public String formatMessage(LogRecord record) {
            return record.getMessage(); // parametreler olay etiketi için kullanılır, mesaja eklenmez
        }
    }
}
