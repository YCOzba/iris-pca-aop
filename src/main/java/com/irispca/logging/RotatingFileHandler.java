package com.irispca.logging;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.logging.ErrorManager;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;

/**
 * Belirli bir boyuta ulaşınca dosyayı döndüren (rotate) log hedefi.
 *
 * <p>{@code app.log} 1 MB'ı geçince {@code app.log.1} olur, eskiler bir kaydırılır
 * ({@code app.log.1 → app.log.2} ...) ve en fazla {@code backups} kadar yedek
 * tutulur. java.util.logging'in {@link Handler} sınıfı genişletilerek (kalıtım)
 * yazılmıştır; JUL'un kendi FileHandler'ı ".lck" kilit dosyaları üretir ve dosya
 * adlarını "app.log.0" biçiminde verir.</p>
 */
final class RotatingFileHandler extends Handler {

    private final Path path;
    private final long maxBytes;
    private final int backups;
    private Writer writer;
    private long size;

    RotatingFileHandler(Path path, long maxBytes, int backups, Formatter formatter, Level level) throws IOException {
        this.path = path;
        this.maxBytes = maxBytes;
        this.backups = backups;
        setFormatter(formatter);
        setLevel(level);
        setEncoding(StandardCharsets.UTF_8.name());
        open();
    }

    private void open() throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        size = Files.exists(path) ? Files.size(path) : 0;
        writer = new BufferedWriter(new OutputStreamWriter(Files.newOutputStream(path,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND), StandardCharsets.UTF_8));
    }

    @Override
    public synchronized void publish(LogRecord record) {
        if (!isLoggable(record)) {
            return;
        }
        try {
            String text = getFormatter().format(record);
            long bytes = text.getBytes(StandardCharsets.UTF_8).length;
            if (maxBytes > 0 && size + bytes > maxBytes && size > 0) {
                rotate();
            }
            writer.write(text);
            size += bytes;
            if (record.getLevel().intValue() >= Level.WARNING.intValue()) {
                writer.flush(); // önemli kayıtlar anında diske
            }
        } catch (IOException e) {
            reportError("log yazılamadı", e, ErrorManager.WRITE_FAILURE);
        }
    }

    private void rotate() throws IOException {
        writer.close();
        for (int i = backups - 1; i >= 1; i--) {
            Path older = Path.of(path + "." + i);
            if (Files.exists(older)) {
                Files.move(older, Path.of(path + "." + (i + 1)), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        if (backups > 0) {
            Files.move(path, Path.of(path + ".1"), StandardCopyOption.REPLACE_EXISTING);
        } else {
            Files.delete(path);
        }
        open();
    }

    @Override
    public synchronized void flush() {
        try {
            writer.flush();
        } catch (IOException e) {
            reportError("flush başarısız", e, ErrorManager.FLUSH_FAILURE);
        }
    }

    @Override
    public synchronized void close() {
        try {
            writer.close();
        } catch (IOException e) {
            reportError("kapatma başarısız", e, ErrorManager.CLOSE_FAILURE);
        }
    }
}
