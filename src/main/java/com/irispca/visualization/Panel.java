package com.irispca.visualization;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.util.Locale;

/**
 * Bir koordinat sistemine sahip çizim alanı: veri koordinatlarını piksele
 * çevirir, eksenleri, ızgarayı ve temel şekilleri (nokta, çizgi, çubuk) çizer.
 */
final class Panel {

    private final Canvas canvas;
    private final Graphics2D g;
    final int x;
    final int y;
    final int w;
    final int h;
    private final double xMin;
    private final double xMax;
    private final double yMin;
    private final double yMax;

    Panel(Canvas canvas, int x, int y, int w, int h, double xMin, double xMax, double yMin, double yMax) {
        this.canvas = canvas;
        this.g = canvas.graphics();
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.xMin = xMin;
        this.xMax = xMax == xMin ? xMin + 1 : xMax;
        this.yMin = yMin;
        this.yMax = yMax == yMin ? yMin + 1 : yMax;
    }

    /** Veri x koordinatını piksel konumuna çevirir. */
    double px(double value) {
        return x + (value - xMin) / (xMax - xMin) * w;
    }

    /** Veri y koordinatını piksel konumuna çevirir (y ekseni yukarı doğru artar). */
    double py(double value) {
        return y + h - (value - yMin) / (yMax - yMin) * h;
    }

    // ------------------------------------------------------------ eksenler
    /** Çerçeve, ızgara, sayı etiketleri ve eksen başlıkları. */
    void axes(String xLabel, String yLabel, boolean xTicks, boolean yTicks) {
        g.setStroke(new BasicStroke(1f));
        if (xTicks) {
            for (double t : ticks(xMin, xMax)) {
                g.setColor(Canvas.GRID);
                g.draw(new Line2D.Double(px(t), y, px(t), y + h));
                g.setColor(Canvas.TEXT);
                g.setFont(Canvas.SMALL_FONT);
                canvas.drawCentered(format(t), (int) px(t), y + h + 16);
            }
        }
        if (yTicks) {
            for (double t : ticks(yMin, yMax)) {
                g.setColor(Canvas.GRID);
                g.draw(new Line2D.Double(x, py(t), x + w, py(t)));
                g.setColor(Canvas.TEXT);
                g.setFont(Canvas.SMALL_FONT);
                String label = format(t);
                g.drawString(label, x - 6 - g.getFontMetrics().stringWidth(label), (int) py(t) + 4);
            }
        }
        g.setColor(Canvas.AXIS);
        g.drawRect(x, y, w, h);
        g.setColor(Canvas.TEXT);
        g.setFont(Canvas.LABEL_FONT);
        if (xLabel != null) {
            canvas.drawCentered(xLabel, x + w / 2, y + h + 38);
        }
        if (yLabel != null) {
            canvas.drawRotated(yLabel, x - (yTicks ? 46 : 14), y + h / 2);
        }
    }

    void title(String text) {
        g.setColor(Canvas.TEXT);
        g.setFont(Canvas.LABEL_FONT.deriveFont(java.awt.Font.BOLD));
        canvas.drawCentered(text, x + w / 2, y - 8);
    }

    // ------------------------------------------------------------ şekiller
    void point(double vx, double vy, Color color, double radius) {
        Ellipse2D dot = new Ellipse2D.Double(px(vx) - radius, py(vy) - radius, 2 * radius, 2 * radius);
        g.setColor(Canvas.withAlpha(color, 190));
        g.fill(dot);
        g.setColor(color.darker());
        g.setStroke(new BasicStroke(0.8f));
        g.draw(dot);
    }

    void line(double x1, double y1, double x2, double y2, Color color, float width, boolean dashed) {
        g.setColor(color);
        g.setStroke(dashed
                ? new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{7f, 5f}, 0f)
                : new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(px(x1), py(y1), px(x2), py(y2)));
    }

    /** Dikey çubuk: [left, right] genişliğinde, bottom'dan top'a. */
    void bar(double left, double right, double bottom, double top, Color color) {
        int x1 = (int) Math.round(px(left));
        int x2 = (int) Math.round(px(right));
        int y1 = (int) Math.round(py(top));
        int y2 = (int) Math.round(py(bottom));
        g.setColor(color);
        g.fillRect(x1, Math.min(y1, y2), Math.max(1, x2 - x1), Math.abs(y2 - y1));
    }

    /** Verilen veri koordinatında ortalanmış metin. */
    void text(String text, double vx, double vy, int dy) {
        text(text, vx, vy, dy, Canvas.TEXT);
    }

    void text(String text, double vx, double vy, int dy, Color color) {
        g.setFont(Canvas.SMALL_FONT);
        g.setColor(color);
        canvas.drawCentered(text, (int) px(vx), (int) py(vy) + dy);
    }

    /** Okun ucu üçgenli çizgi (biplot için). */
    void arrow(double x1, double y1, double x2, double y2, Color color) {
        line(x1, y1, x2, y2, color, 2.2f, false);
        double angle = Math.atan2(py(y2) - py(y1), px(x2) - px(x1));
        int size = 10;
        int[] xs = {(int) px(x2), (int) (px(x2) - size * Math.cos(angle - 0.4)), (int) (px(x2) - size * Math.cos(angle + 0.4))};
        int[] ys = {(int) py(y2), (int) (py(y2) - size * Math.sin(angle - 0.4)), (int) (py(y2) - size * Math.sin(angle + 0.4))};
        g.setColor(color);
        g.fillPolygon(xs, ys, 3);
    }

    // ------------------------------------------------------------ yardımcılar
    /** Eksen için "yuvarlak" tik değerleri (1, 2, 5 × 10^n adımlarıyla). */
    static double[] ticks(double min, double max) {
        double rawStep = (max - min) / 5;
        double magnitude = Math.pow(10, Math.floor(Math.log10(rawStep)));
        double normalized = rawStep / magnitude;
        double step = (normalized < 1.5 ? 1 : normalized < 3 ? 2 : normalized < 7 ? 5 : 10) * magnitude;
        double first = Math.ceil(min / step - 1e-9) * step;
        int count = (int) Math.floor((max - first) / step + 1e-9) + 1;
        double[] ticks = new double[Math.max(0, count)];
        for (int i = 0; i < ticks.length; i++) {
            ticks[i] = first + i * step;
            if (Math.abs(ticks[i]) < step * 1e-9) {
                ticks[i] = 0; // -0.0 görünmesin
            }
        }
        return ticks;
    }

    static String format(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1e6) {
            return String.valueOf((long) value);
        }
        String text = String.format(Locale.ROOT, "%.3f", value);
        return text.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    int textWidth(String text) {
        FontMetrics fm = g.getFontMetrics(Canvas.SMALL_FONT);
        return fm.stringWidth(text);
    }
}
