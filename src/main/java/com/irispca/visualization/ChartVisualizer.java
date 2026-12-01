package com.irispca.visualization;

import com.irispca.aop.aspects.PerformanceAspect.MethodMetrics;
import com.irispca.data.IrisDataset;
import com.irispca.math.Stats;
import com.irispca.pca.PcaModel;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tüm grafikleri Java2D ile çizip PNG olarak kaydeden sınıf.
 *
 * <p>Yalnızca çizim mantığı içerir. Girdi kontrolleri (ör. 3B grafik için en az
 * 3 bileşen) ValidationAspect'te, kayıt hataları ErrorHandlingAspect'te ele alınır.</p>
 */
public class ChartVisualizer implements Visualizer {

    /** Sınıf renkleri: setosa (mavi), versicolor (turuncu), virginica (yeşil). */
    static final List<Color> CLASS_COLORS = List.of(
            new Color(0x4C, 0x72, 0xB0), new Color(0xDD, 0x84, 0x52), new Color(0x55, 0xA8, 0x68));
    private static final Color PRIMARY = new Color(0x4C, 0x72, 0xB0);
    private static final Color SECONDARY = new Color(0xDD, 0x84, 0x52);
    private static final Color ARROW = new Color(0xC4, 0x3C, 0x39);

    private final Path outputDir;

    public ChartVisualizer(Path outputDir) {
        this.outputDir = outputDir;
        System.setProperty("java.awt.headless", "true"); // ekran olmadan çizim
    }

    @Override
    public Path getOutputDir() {
        return outputDir;
    }

    // ================================================================ veri seti
    @Override
    public Path plotFeatureDistributions(IrisDataset dataset) {
        Canvas canvas = new Canvas(1100, 820, "Özelliklerin Türlere Göre Dağılımı");
        double[][] x = dataset.getFeatures();
        int[] y = labels(dataset);
        for (int f = 0; f < 4; f++) {
            int col = f % 2;
            int row = f / 2;
            histogramPanel(canvas, 100 + col * 520, 90 + row * 360, 430, 270, Stats.column(x, f), y,
                    IrisDataset.FEATURE_LABELS_TR.get(IrisDataset.FEATURE_NAMES.get(f)), "Frekans", true, true);
        }
        canvas.legend(960, 50, IrisDataset.TARGET_NAMES, CLASS_COLORS);
        return canvas.save(outputDir.resolve("01_ozellik_dagilimlari.png"));
    }

    @Override
    public Path plotCorrelationHeatmap(IrisDataset dataset) {
        double[][] corr = Stats.correlationMatrix(dataset.getFeatures());
        Canvas canvas = new Canvas(800, 680, "Özellikler Arası Korelasyon Matrisi (Pearson)");
        heatmap(canvas, corr, IrisDataset.FEATURE_NAMES, IrisDataset.FEATURE_NAMES, 190, 110, 120, 120, 1.0);
        colorBar(canvas, 700, 110, 480, -1, 1);
        return canvas.save(outputDir.resolve("02_korelasyon_matrisi.png"));
    }

    @Override
    public Path plotPairplot(IrisDataset dataset) {
        Canvas canvas = new Canvas(1120, 1120, "Özellik Çiftleri (Pairplot)");
        double[][] x = dataset.getFeatures();
        int[] y = labels(dataset);
        int size = 220;
        int gap = 28;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                int px = 110 + c * (size + gap);
                int py = 80 + r * (size + gap);
                String xLabel = r == 3 ? IrisDataset.FEATURE_NAMES.get(c) : null;
                String yLabel = c == 0 ? IrisDataset.FEATURE_NAMES.get(r) : null;
                if (r == c) {
                    histogramPanel(canvas, px, py, size, size, Stats.column(x, c), y, xLabel, yLabel, r == 3, false);
                } else {
                    double[] xs = Stats.column(x, c);
                    double[] ys = Stats.column(x, r);
                    Panel p = canvas.panel(px, py, size, size, min(xs) - pad(xs), max(xs) + pad(xs),
                            min(ys) - pad(ys), max(ys) + pad(ys));
                    p.axes(xLabel, yLabel, r == 3, c == 0);
                    for (int i = 0; i < xs.length; i++) {
                        p.point(xs[i], ys[i], CLASS_COLORS.get(y[i]), 2.8);
                    }
                }
            }
        }
        canvas.legend(960, 40, IrisDataset.TARGET_NAMES, CLASS_COLORS);
        return canvas.save(outputDir.resolve("03_ozellik_ciftleri.png"));
    }

    // ================================================================ PCA
    @Override
    public Path plotScree(PcaModel pca) {
        double[] eigen = pca.getAllEigenvalues();
        double total = Arrays.stream(eigen).sum();
        int d = eigen.length;
        Canvas canvas = new Canvas(900, 620, "Scree Grafiği: Açıklanan Varyans");
        Panel p = canvas.panel(100, 80, 740, 440, 0.4, d + 0.6, 0, 108);
        p.axes("Temel bileşen", "Açıklanan varyans (%)", false, true);
        double cumulative = 0;
        double previousX = 0;
        double previousY = 0;
        for (int i = 0; i < d; i++) {
            double ratio = eigen[i] / total * 100;
            cumulative += ratio;
            p.bar(i + 1 - 0.3, i + 1 + 0.3, 0, ratio, PRIMARY);
            String label = String.format(Locale.ROOT, "%%%.2f", ratio);
            if (ratio > 10) {
                p.text(label, i + 1, ratio, 20, Color.WHITE); // uzun çubukta etiket içeride
            } else {
                p.text(label, i + 1, ratio, -6);
            }
            p.text("PC" + (i + 1), i + 1, 0, 18);
            if (i > 0) {
                p.line(previousX, previousY, i + 1, cumulative, SECONDARY, 2.5f, false);
            }
            previousX = i + 1;
            previousY = cumulative;
        }
        cumulative = 0;
        for (int i = 0; i < d; i++) {
            cumulative += eigen[i] / total * 100;
            p.point(i + 1, cumulative, SECONDARY, 5);
        }
        p.line(0.4, 95, d + 0.6, 95, Color.GRAY, 1.2f, true);
        p.text("%95 eşiği", d + 0.25, 95, -6);
        canvas.legend(560, 360, List.of("Bileşen başına varyans", "Kümülatif varyans"), List.of(PRIMARY, SECONDARY));
        return canvas.save(outputDir.resolve("04_scree_grafigi.png"));
    }

    @Override
    public Path plotPca2d(double[][] z, int[] y, PcaModel pca) {
        double[] ratios = pca.getExplainedVarianceRatio();
        double[] xs = Stats.column(z, 0);
        double[] ys = Stats.column(z, 1);
        Canvas canvas = new Canvas(900, 720, "PCA: İlk İki Temel Bileşen");
        Panel p = canvas.panel(100, 70, 740, 560, min(xs) - pad(xs), max(xs) + pad(xs),
                min(ys) - pad(ys), max(ys) + pad(ys));
        p.axes(axisLabel(1, ratios[0]), axisLabel(2, ratios[1]), true, true);
        for (int i = 0; i < xs.length; i++) {
            p.point(xs[i], ys[i], CLASS_COLORS.get(y[i]), 5);
        }
        canvas.legend(705, 82, IrisDataset.TARGET_NAMES, CLASS_COLORS);
        return canvas.save(outputDir.resolve("05_pca_2d.png"));
    }

    @Override
    public Path plotPca3d(double[][] z, int[] y, PcaModel pca) {
        double[] ratios = pca.getExplainedVarianceRatio();
        Canvas canvas = new Canvas(900, 780, "PCA: İlk Üç Temel Bileşen (3B)");
        Graphics2D g = canvas.graphics();
        double[][] normalized = new double[z.length][3];
        for (int axis = 0; axis < 3; axis++) {
            double[] column = Stats.column(z, axis);
            double lo = min(column);
            double hi = max(column);
            for (int i = 0; i < z.length; i++) {
                normalized[i][axis] = 2 * (column[i] - lo) / (hi - lo) - 1;
            }
        }
        Projection projection = new Projection(450, 430, 230, Math.toRadians(-30), Math.toRadians(22));

        // Kutu kenarları
        g.setStroke(new BasicStroke(1f));
        g.setColor(Canvas.GRID.darker());
        int[][] signs = {{-1, -1, -1}, {1, -1, -1}, {-1, 1, -1}, {1, 1, -1}, {-1, -1, 1}, {1, -1, 1}, {-1, 1, 1}, {1, 1, 1}};
        for (int a = 0; a < signs.length; a++) {
            for (int b = a + 1; b < signs.length; b++) {
                int differences = 0;
                for (int k = 0; k < 3; k++) {
                    differences += signs[a][k] != signs[b][k] ? 1 : 0;
                }
                if (differences == 1) {
                    double[] p1 = projection.apply(signs[a][0], signs[a][1], signs[a][2]);
                    double[] p2 = projection.apply(signs[b][0], signs[b][1], signs[b][2]);
                    g.draw(new Line2D.Double(p1[0], p1[1], p2[0], p2[1]));
                }
            }
        }
        // Noktalar: uzaktakiler önce çizilir (ressam algoritması)
        Integer[] order = new Integer[z.length];
        double[] depth = new double[z.length];
        for (int i = 0; i < z.length; i++) {
            order[i] = i;
            depth[i] = projection.apply(normalized[i][0], normalized[i][1], normalized[i][2])[2];
        }
        Arrays.sort(order, (a, b) -> Double.compare(depth[a], depth[b]));
        for (int i : order) {
            double[] s = projection.apply(normalized[i][0], normalized[i][1], normalized[i][2]);
            Ellipse2D dot = new Ellipse2D.Double(s[0] - 5, s[1] - 5, 10, 10);
            g.setColor(Canvas.withAlpha(CLASS_COLORS.get(y[i]), 210));
            g.fill(dot);
            g.setColor(CLASS_COLORS.get(y[i]).darker());
            g.draw(dot);
        }
        // Eksen adları
        g.setFont(Canvas.LABEL_FONT);
        g.setColor(Canvas.TEXT);
        double[] l1 = projection.apply(0, 1, -1);    // ön-alt kenarın ortası (PC1)
        double[] l2 = projection.apply(1, 0, -1);    // sağ-alt kenarın ortası (PC2)
        double[] l3 = projection.apply(-1, -1, 0);   // en soldaki dikey kenarın ortası (PC3)
        canvas.drawCentered(axisLabel(1, ratios[0]), (int) l1[0], (int) l1[1] + 34);
        g.drawString(axisLabel(2, ratios[1]), (int) l2[0] + 14, (int) l2[1] + 24);
        canvas.drawRotated(axisLabel(3, ratios[2]), (int) l3[0] - 14, (int) l3[1]);
        canvas.legend(740, 60, IrisDataset.TARGET_NAMES, CLASS_COLORS);
        return canvas.save(outputDir.resolve("06_pca_3d.png"));
    }

    @Override
    public Path plotBiplot(double[][] z, int[] y, PcaModel pca, List<String> featureNames) {
        double[] ratios = pca.getExplainedVarianceRatio();
        double[][] components = pca.getComponents();
        double[] xs = Stats.column(z, 0);
        double[] ys = Stats.column(z, 1);
        double scaleX = 1.0 / (max(xs) - min(xs));
        double scaleY = 1.0 / (max(ys) - min(ys));
        Canvas canvas = new Canvas(900, 760, "Biplot: Örnekler ve Özellik Vektörleri");
        Panel p = canvas.panel(100, 70, 700, 600, -1, 1, -1, 1);
        p.axes(axisLabel(1, ratios[0]), axisLabel(2, ratios[1]), true, true);
        p.line(-1, 0, 1, 0, Canvas.AXIS, 1f, true);
        p.line(0, -1, 0, 1, Canvas.AXIS, 1f, true);
        for (int i = 0; i < xs.length; i++) {
            p.point(xs[i] * scaleX, ys[i] * scaleY, CLASS_COLORS.get(y[i]), 4);
        }
        // Oklar ve etiketler; birbirine çok yakın etiketler dikeyde aralanır.
        Graphics2D g = canvas.graphics();
        g.setFont(Canvas.LABEL_FONT.deriveFont(java.awt.Font.BOLD));
        FontMetrics fm = g.getFontMetrics();
        Integer[] order = new Integer[featureNames.size()];
        double[] labelY = new double[featureNames.size()];
        for (int f = 0; f < order.length; f++) {
            order[f] = f;
            labelY[f] = p.py(components[1][f]) + 5;
            p.arrow(0, 0, components[0][f], components[1][f], ARROW);
        }
        Arrays.sort(order, (a, b) -> Double.compare(labelY[a], labelY[b]));
        for (int i = 1; i < order.length; i++) {
            double previous = labelY[order[i - 1]];
            if (labelY[order[i]] - previous < 18) {
                labelY[order[i]] = previous + 18;
            }
        }
        g.setColor(ARROW.darker());
        for (int f = 0; f < order.length; f++) {
            double tipX = p.px(components[0][f]);
            String name = featureNames.get(f);
            int textX = components[0][f] >= 0 ? (int) tipX + 10 : (int) tipX - 10 - fm.stringWidth(name);
            g.drawString(name, textX, (int) labelY[f]);
        }
        canvas.legend(675, 82, IrisDataset.TARGET_NAMES, CLASS_COLORS);
        return canvas.save(outputDir.resolve("07_biplot.png"));
    }

    @Override
    public Path plotLoadingsHeatmap(PcaModel pca, List<String> featureNames) {
        double[][] loadings = pca.loadings();
        int k = loadings[0].length;
        List<String> columns = new ArrayList<>();
        for (int i = 0; i < k; i++) {
            columns.add("PC" + (i + 1));
        }
        Canvas canvas = new Canvas(220 + k * 130 + 140, 560, "Yük Matrisi (Loadings): Özellik - Bileşen Korelasyonu");
        heatmap(canvas, loadings, featureNames, columns, 190, 110, 130, 90, 1.0);
        colorBar(canvas, 220 + k * 130 + 30, 110, 360, -1, 1);
        return canvas.save(outputDir.resolve("08_yuk_matrisi.png"));
    }

    @Override
    public Path plotReconstructionError(Map<Integer, Double> errors) {
        double maxError = errors.values().stream().mapToDouble(Double::doubleValue).max().orElse(1);
        int d = errors.size();
        Canvas canvas = new Canvas(860, 580, "Bileşen Sayısına Göre Yeniden Kurma Hatası");
        Panel p = canvas.panel(110, 80, 700, 400, 0.4, d + 0.6, 0, maxError * 1.15);
        p.axes("Kullanılan bileşen sayısı (k)", "Ortalama kare hata (MSE)", false, true);
        errors.forEach((k, error) -> {
            p.bar(k - 0.3, k + 0.3, 0, error, PRIMARY);
            p.text(String.format(Locale.ROOT, "%.4f", error), k, error, -6);
            p.text("k=" + k, k, 0, 18);
        });
        return canvas.save(outputDir.resolve("09_yeniden_kurma_hatasi.png"));
    }

    // ================================================================ AOP
    @Override
    public Path plotPerformance(List<MethodMetrics> metrics) {
        List<MethodMetrics> top = metrics.subList(0, Math.min(14, metrics.size()));
        int n = Math.max(1, top.size());
        double maxTotal = top.stream().mapToDouble(MethodMetrics::totalMs).max().orElse(1);
        Canvas canvas = new Canvas(1150, 150 + n * 40, "AOP Performans Metrikleri (metod başına toplam süre)");
        Panel p = canvas.panel(360, 70, 700, n * 40, 0, maxTotal * 1.3, 0, n);
        p.axes("Toplam süre (ms)", null, true, false);
        Graphics2D g = canvas.graphics();
        for (int i = 0; i < top.size(); i++) {
            MethodMetrics m = top.get(i);
            double top0 = n - i - 0.2;
            p.bar(0, m.totalMs(), n - i - 0.8, top0, m.errors() > 0 ? ARROW : PRIMARY);
            g.setFont(Canvas.SMALL_FONT);
            g.setColor(Canvas.TEXT);
            FontMetrics fm = g.getFontMetrics();
            int baseline = (int) p.py(n - i - 0.5) + 4;
            g.drawString(m.method(), p.x - 10 - fm.stringWidth(m.method()), baseline);
            String info = String.format(Locale.ROOT, "%.2f ms  (%d çağrı%s)", m.totalMs(), m.calls(),
                    m.errors() > 0 ? ", " + m.errors() + " hata" : "");
            g.drawString(info, (int) p.px(m.totalMs()) + 6, baseline);
        }
        return canvas.save(outputDir.resolve("10_performans_metrikleri.png"));
    }

    // ================================================================ yardımcılar
    private static void histogramPanel(Canvas canvas, int x, int y, int w, int h, double[] values, int[] labels,
                                       String xLabel, String yLabel, boolean xTicks, boolean yTicks) {
        int bins = 15;
        double lo = min(values);
        double hi = max(values);
        double width = (hi - lo) / bins;
        int classes = CLASS_COLORS.size();
        int[][] counts = new int[classes][bins];
        int maxCount = 1;
        for (int i = 0; i < values.length; i++) {
            int bin = Math.min(bins - 1, (int) ((values[i] - lo) / width));
            counts[labels[i]][bin]++;
            maxCount = Math.max(maxCount, counts[labels[i]][bin]);
        }
        Panel p = canvas.panel(x, y, w, h, lo - width / 2, hi + width / 2, 0, maxCount * 1.1);
        p.axes(xLabel, yLabel, xTicks, yTicks);
        for (int c = 0; c < classes; c++) {
            for (int b = 0; b < bins; b++) {
                if (counts[c][b] > 0) {
                    p.bar(lo + b * width, lo + (b + 1) * width, 0, counts[c][b], Canvas.withAlpha(CLASS_COLORS.get(c), 120));
                }
            }
        }
    }

    /** Değerleri renkli hücrelerle gösteren ısı haritası. */
    private static void heatmap(Canvas canvas, double[][] values, List<String> rows, List<String> columns,
                                int x0, int y0, int cellW, int cellH, double scale) {
        Graphics2D g = canvas.graphics();
        for (int r = 0; r < values.length; r++) {
            for (int c = 0; c < values[r].length; c++) {
                Color color = Canvas.diverging(values[r][c] / scale);
                g.setColor(color);
                g.fillRect(x0 + c * cellW, y0 + r * cellH, cellW, cellH);
                g.setColor(Color.WHITE);
                g.drawRect(x0 + c * cellW, y0 + r * cellH, cellW, cellH);
                g.setColor(Canvas.textOn(color));
                g.setFont(Canvas.LABEL_FONT.deriveFont(java.awt.Font.BOLD));
                canvas.drawCentered(String.format(Locale.ROOT, "%.2f", values[r][c]),
                        x0 + c * cellW + cellW / 2, y0 + r * cellH + cellH / 2 + 5);
            }
        }
        g.setColor(Canvas.TEXT);
        g.setFont(Canvas.LABEL_FONT);
        FontMetrics fm = g.getFontMetrics();
        for (int r = 0; r < rows.size(); r++) {
            g.drawString(rows.get(r), x0 - 10 - fm.stringWidth(rows.get(r)), y0 + r * cellH + cellH / 2 + 5);
        }
        for (int c = 0; c < columns.size(); c++) {
            canvas.drawCentered(columns.get(c), x0 + c * cellW + cellW / 2, y0 - 10);
        }
    }

    private static void colorBar(Canvas canvas, int x, int y, int h, double lo, double hi) {
        Graphics2D g = canvas.graphics();
        for (int i = 0; i < h; i++) {
            double value = hi - (hi - lo) * i / (h - 1);
            g.setColor(Canvas.diverging(value));
            g.fillRect(x, y + i, 22, 1);
        }
        g.setColor(Canvas.AXIS);
        g.drawRect(x, y, 22, h);
        g.setFont(Canvas.SMALL_FONT);
        g.setColor(Canvas.TEXT);
        for (double t : new double[]{hi, (hi + lo) / 2, lo}) {
            int ty = (int) (y + (hi - t) / (hi - lo) * h);
            g.drawString(Panel.format(t), x + 28, ty + 4);
        }
    }

    private static int[] labels(IrisDataset dataset) {
        String[] species = dataset.getSpecies();
        int[] labels = new int[species.length];
        for (int i = 0; i < species.length; i++) {
            labels[i] = Math.max(0, IrisDataset.TARGET_NAMES.indexOf(species[i]));
        }
        return labels;
    }

    private static String axisLabel(int component, double ratio) {
        return String.format(Locale.ROOT, "PC%d (%%%.2f varyans)", component, ratio * 100);
    }

    private static double min(double[] values) {
        return Arrays.stream(values).filter(v -> !Double.isNaN(v)).min().orElse(0);
    }

    private static double max(double[] values) {
        return Arrays.stream(values).filter(v -> !Double.isNaN(v)).max().orElse(1);
    }

    private static double pad(double[] values) {
        return (max(values) - min(values)) * 0.06;
    }

    /** 3B noktayı 2B ekrana izdüşüren basit ortografik kamera. */
    private static final class Projection {
        private final double cx;
        private final double cy;
        private final double scale;
        private final double azimuth;
        private final double elevation;

        Projection(double cx, double cy, double scale, double azimuth, double elevation) {
            this.cx = cx;
            this.cy = cy;
            this.scale = scale;
            this.azimuth = azimuth;
            this.elevation = elevation;
        }

        /** @return {ekranX, ekranY, derinlik} */
        double[] apply(double x, double y, double z) {
            double xr = x * Math.cos(azimuth) - y * Math.sin(azimuth);
            double yr = x * Math.sin(azimuth) + y * Math.cos(azimuth);
            double sy = z * Math.cos(elevation) - yr * Math.sin(elevation);
            double depth = yr * Math.cos(elevation) + z * Math.sin(elevation);
            return new double[]{cx + xr * scale, cy - sy * scale, depth};
        }
    }

    @Override
    public String toString() {
        return "ChartVisualizer(" + outputDir + ")";
    }
}
