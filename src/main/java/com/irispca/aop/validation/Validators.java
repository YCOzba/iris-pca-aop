package com.irispca.aop.validation;

/**
 * Yeniden kullanılabilir genel doğrulama kuralları kütüphanesi (sayısal matrisler için).
 * Alana özgü kurallar (PCA, veri seti) {@code config.ValidationRules} içindedir.
 */
public final class Validators {

    private Validators() {
    }

    public static Validator notNull() {
        return Validator.of("not_null", (value, jp) -> {
            if (value == null) {
                throw new IllegalArgumentException("değer null olamaz");
            }
        });
    }

    /** Dikdörtgen (tüm satırları aynı uzunlukta) ve boş olmayan double[][] olmalı. */
    public static Validator is2dNumeric() {
        return Validator.of("is_2d_numeric", (value, jp) -> {
            double[][] m = matrix(value);
            if (m.length == 0 || m[0].length == 0) {
                throw new IllegalArgumentException("matris boş");
            }
            for (int i = 0; i < m.length; i++) {
                if (m[i] == null || m[i].length != m[0].length) {
                    throw new IllegalArgumentException("matris dikdörtgen değil (satır " + i + ")");
                }
            }
        });
    }

    public static Validator noMissingValues() {
        return Validator.of("no_missing_values", (value, jp) -> {
            int missing = 0;
            for (double[] row : matrix(value)) {
                for (double v : row) {
                    if (Double.isNaN(v)) {
                        missing++;
                    }
                }
            }
            if (missing > 0) {
                throw new IllegalArgumentException(missing + " adet eksik değer (NaN) var");
            }
        });
    }

    public static Validator allFinite() {
        return Validator.of("all_finite", (value, jp) -> {
            for (double[] row : matrix(value)) {
                for (double v : row) {
                    if (Double.isInfinite(v)) {
                        throw new IllegalArgumentException("sonsuz (Infinity) değer var");
                    }
                }
            }
        });
    }

    public static Validator minSamples(int n) {
        return Validator.of("min_samples(" + n + ")", (value, jp) -> {
            int rows = matrix(value).length;
            if (rows < n) {
                throw new IllegalArgumentException("en az " + n + " örnek gerekli, " + rows + " var");
            }
        });
    }

    public static Validator minColumns(int n) {
        return Validator.of("min_columns(" + n + ")", (value, jp) -> {
            double[][] m = matrix(value);
            int cols = m.length == 0 ? 0 : m[0].length;
            if (cols < n) {
                throw new IllegalArgumentException("en az " + n + " sütun gerekli, " + cols + " var");
            }
        });
    }

    /** Her sütunun varyansı sıfırdan büyük olmalı (aksi halde standartlaştırmada 0'a bölünür). */
    public static Validator nonZeroVariance() {
        return Validator.of("non_zero_variance", (value, jp) -> {
            double[][] m = matrix(value);
            for (int j = 0; j < m[0].length; j++) {
                double min = Double.POSITIVE_INFINITY;
                double max = Double.NEGATIVE_INFINITY;
                for (double[] row : m) {
                    min = Math.min(min, row[j]);
                    max = Math.max(max, row[j]);
                }
                if (max - min == 0) {
                    throw new IllegalArgumentException(j + ". sütunun varyansı sıfır (sabit sütun)");
                }
            }
        });
    }

    /** Sütun ortalamaları ≈ 0 ve standart sapmaları ≈ 1 olmalı (z-skor sonrası son koşul). */
    public static Validator isStandardized(double tolerance) {
        return Validator.of("is_standardized", (value, jp) -> {
            double[][] m = matrix(value);
            int n = m.length;
            for (int j = 0; j < m[0].length; j++) {
                double mean = 0;
                for (double[] row : m) {
                    mean += row[j];
                }
                mean /= n;
                double var = 0;
                for (double[] row : m) {
                    var += (row[j] - mean) * (row[j] - mean);
                }
                double std = Math.sqrt(var / n);
                if (Math.abs(mean) > tolerance || Math.abs(std - 1) > tolerance) {
                    throw new IllegalArgumentException(String.format(
                            "%d. sütun standart değil (ort=%.4g, std=%.4g)", j, mean, std));
                }
            }
        });
    }

    static double[][] matrix(Object value) {
        if (!(value instanceof double[][])) {
            throw new IllegalArgumentException("double[][] bekleniyordu, "
                    + (value == null ? "null" : value.getClass().getSimpleName()) + " geldi");
        }
        return (double[][]) value;
    }
}
