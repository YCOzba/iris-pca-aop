package com.irispca.math;

import java.util.Arrays;

/** Temel istatistik fonksiyonları (pandas/NumPy ile aynı tanımlar). */
public final class Stats {

    private Stats() {
    }

    public static double mean(double[] values) {
        double sum = 0;
        for (double v : values) {
            sum += v;
        }
        return sum / values.length;
    }

    /**
     * Varyans.
     *
     * @param ddof serbestlik derecesi düzeltmesi: 0 = popülasyon, 1 = örneklem
     */
    public static double variance(double[] values, int ddof) {
        double m = mean(values);
        double sum = 0;
        for (double v : values) {
            sum += (v - m) * (v - m);
        }
        return sum / (values.length - ddof);
    }

    public static double std(double[] values, int ddof) {
        return Math.sqrt(variance(values, ddof));
    }

    /** Doğrusal enterpolasyonlu yüzdelik (q ∈ [0, 1]). */
    public static double quantile(double[] values, double q) {
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        double rank = q * (sorted.length - 1);
        int low = (int) Math.floor(rank);
        int high = (int) Math.ceil(rank);
        return sorted[low] + (rank - low) * (sorted[high] - sorted[low]);
    }

    public static double median(double[] values) {
        return quantile(values, 0.5);
    }

    /** Düzeltilmiş Fisher-Pearson çarpıklık katsayısı (pandas {@code skew()} ile aynı). */
    public static double skewness(double[] values) {
        int n = values.length;
        double m = mean(values);
        double m2 = 0;
        double m3 = 0;
        for (double v : values) {
            double d = v - m;
            m2 += d * d;
            m3 += d * d * d;
        }
        m2 /= n;
        m3 /= n;
        if (m2 == 0) {
            return 0;
        }
        return Math.sqrt((double) n * (n - 1)) / (n - 2) * (m3 / Math.pow(m2, 1.5));
    }

    /** Pearson korelasyon katsayısı. */
    public static double correlation(double[] a, double[] b) {
        double ma = mean(a);
        double mb = mean(b);
        double cov = 0;
        double va = 0;
        double vb = 0;
        for (int i = 0; i < a.length; i++) {
            cov += (a[i] - ma) * (b[i] - mb);
            va += (a[i] - ma) * (a[i] - ma);
            vb += (b[i] - mb) * (b[i] - mb);
        }
        return cov / Math.sqrt(va * vb);
    }

    /** Matrisin j. sütunu. */
    public static double[] column(double[][] matrix, int j) {
        double[] col = new double[matrix.length];
        for (int i = 0; i < matrix.length; i++) {
            col[i] = matrix[i][j];
        }
        return col;
    }

    /** Korelasyon matrisi (özellik × özellik). */
    public static double[][] correlationMatrix(double[][] x) {
        int d = x[0].length;
        double[][] corr = new double[d][d];
        for (int i = 0; i < d; i++) {
            for (int j = 0; j < d; j++) {
                corr[i][j] = i == j ? 1.0 : correlation(column(x, i), column(x, j));
            }
        }
        return corr;
    }

    /** Değeri verilen ondalık basamağa yuvarlar (raporlar için). */
    public static double round(double value, int digits) {
        double scale = Math.pow(10, digits);
        return Math.round(value * scale) / scale;
    }
}
