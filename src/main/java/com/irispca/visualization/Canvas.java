package com.irispca.visualization;

import com.irispca.exception.VisualizationException;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Bir PNG görselinin tamamı: başlık, bir veya daha fazla {@link Panel} ve lejant.
 * Java'nın standart 2B çizim API'si (Java2D) ile çizilir; harici grafik
 * kütüphanesi gerekmez.
 */
final class Canvas {

    static final Font TITLE_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 20);
    static final Font LABEL_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    static final Font SMALL_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    static final Color TEXT = new Color(0x33, 0x33, 0x33);
    static final Color GRID = new Color(0xE5, 0xE5, 0xE5);
    static final Color AXIS = new Color(0x88, 0x88, 0x88);

    private final BufferedImage image;
    private final Graphics2D g;
    private final int width;
    private final int height;

    Canvas(int width, int height, String title) {
        this.width = width;
        this.height = height;
        this.image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        this.g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        if (title != null) {
            g.setFont(TITLE_FONT);
            g.setColor(TEXT);
            drawCentered(title, width / 2, 34);
        }
    }

    Graphics2D graphics() {
        return g;
    }

    int width() {
        return width;
    }

    int height() {
        return height;
    }

    /** Çizim alanı oluşturur (piksel konumu + veri aralığı). */
    Panel panel(int x, int y, int w, int h, double xMin, double xMax, double yMin, double yMax) {
        return new Panel(this, x, y, w, h, xMin, xMax, yMin, yMax);
    }

    void drawCentered(String text, int cx, int baselineY) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, baselineY);
    }

    void drawRotated(String text, int cx, int cy) {
        Graphics2D r = (Graphics2D) g.create();
        r.translate(cx, cy);
        r.rotate(-Math.PI / 2);
        FontMetrics fm = r.getFontMetrics();
        r.drawString(text, -fm.stringWidth(text) / 2, 0);
        r.dispose();
    }

    /** Renkli kutucuklarla lejant çizer. */
    void legend(int x, int y, List<String> labels, List<Color> colors) {
        g.setFont(LABEL_FONT);
        FontMetrics fm = g.getFontMetrics();
        int maxWidth = labels.stream().mapToInt(fm::stringWidth).max().orElse(0);
        int boxHeight = labels.size() * 22 + 10;
        g.setColor(new Color(255, 255, 255, 230));
        g.fillRect(x, y, maxWidth + 44, boxHeight);
        g.setColor(GRID.darker());
        g.setStroke(new BasicStroke(1f));
        g.drawRect(x, y, maxWidth + 44, boxHeight);
        for (int i = 0; i < labels.size(); i++) {
            g.setColor(colors.get(i));
            g.fillOval(x + 10, y + 10 + i * 22, 13, 13);
            g.setColor(TEXT);
            g.drawString(labels.get(i), x + 32, y + 22 + i * 22);
        }
    }

    /** Görseli PNG olarak kaydeder. */
    Path save(Path path) {
        g.dispose();
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            ImageIO.write(image, "png", path.toFile());
            return path;
        } catch (IOException e) {
            throw new VisualizationException("grafik kaydedilemedi: " + path, e);
        }
    }

    /** -1..1 aralığı için mavi-beyaz-kırmızı ıraksak renk skalası. */
    static Color diverging(double value) {
        double t = Math.max(-1, Math.min(1, value));
        Color end = t < 0 ? new Color(0x3B, 0x6F, 0xB6) : new Color(0xC4, 0x3C, 0x39);
        double a = Math.abs(t);
        return new Color(
                (int) Math.round(255 + (end.getRed() - 255) * a),
                (int) Math.round(255 + (end.getGreen() - 255) * a),
                (int) Math.round(255 + (end.getBlue() - 255) * a));
    }

    /** Arka plan rengine göre okunaklı yazı rengi. */
    static Color textOn(Color background) {
        double luminance = 0.299 * background.getRed() + 0.587 * background.getGreen() + 0.114 * background.getBlue();
        return luminance < 140 ? Color.WHITE : TEXT;
    }

    static Color withAlpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }
}
