package com.irispca.math;

/**
 * PCA için gereken temel matris işlemleri.
 * Matrisler {@code double[satır][sütun]} olarak tutulur.
 */
public final class Matrices {

    private Matrices() {
    }

    /** Her sütunun ortalaması. */
    public static double[] columnMeans(double[][] x) {
        int n = x.length;
        int d = x[0].length;
        double[] means = new double[d];
        for (double[] row : x) {
            for (int j = 0; j < d; j++) {
                means[j] += row[j];
            }
        }
        for (int j = 0; j < d; j++) {
            means[j] /= n;
        }
        return means;
    }

    /** Merkezleme: X - μ (her satırdan ortalama vektörü çıkarılır). */
    public static double[][] subtractRow(double[][] x, double[] vector) {
        double[][] result = new double[x.length][];
        for (int i = 0; i < x.length; i++) {
            result[i] = new double[x[i].length];
            for (int j = 0; j < x[i].length; j++) {
                result[i][j] = x[i][j] - vector[j];
            }
        }
        return result;
    }

    /** Her satıra vektör ekler: X + μ. */
    public static double[][] addRow(double[][] x, double[] vector) {
        double[] negative = new double[vector.length];
        for (int j = 0; j < vector.length; j++) {
            negative[j] = -vector[j];
        }
        return subtractRow(x, negative);
    }

    /** Örneklem kovaryans matrisi: C = Xcᵀ·Xc / (n - 1). Xc merkezlenmiş olmalı. */
    public static double[][] covariance(double[][] centered) {
        int n = centered.length;
        int d = centered[0].length;
        double[][] cov = new double[d][d];
        for (int a = 0; a < d; a++) {
            for (int b = a; b < d; b++) {
                double sum = 0;
                for (double[] row : centered) {
                    sum += row[a] * row[b];
                }
                cov[a][b] = sum / (n - 1);
                cov[b][a] = cov[a][b]; // simetrik
            }
        }
        return cov;
    }

    /** Matris çarpımı A·B. */
    public static double[][] multiply(double[][] a, double[][] b) {
        int n = a.length;
        int m = b[0].length;
        int inner = b.length;
        double[][] result = new double[n][m];
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < inner; k++) {
                double aik = a[i][k];
                for (int j = 0; j < m; j++) {
                    result[i][j] += aik * b[k][j];
                }
            }
        }
        return result;
    }

    public static double[][] transpose(double[][] a) {
        double[][] t = new double[a[0].length][a.length];
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < a[0].length; j++) {
                t[j][i] = a[i][j];
            }
        }
        return t;
    }

    /** Matris-vektör çarpımı A·v. */
    public static double[] multiply(double[][] a, double[] v) {
        double[] result = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < v.length; j++) {
                result[i] += a[i][j] * v[j];
            }
        }
        return result;
    }

    public static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }

    public static double[][] identity(int n) {
        double[][] id = new double[n][n];
        for (int i = 0; i < n; i++) {
            id[i][i] = 1.0;
        }
        return id;
    }

    public static double[][] copy(double[][] a) {
        double[][] c = new double[a.length][];
        for (int i = 0; i < a.length; i++) {
            c[i] = a[i].clone();
        }
        return c;
    }

    /** İki matris arasındaki en büyük mutlak fark. */
    public static double maxAbsDifference(double[][] a, double[][] b) {
        double max = 0;
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < a[i].length; j++) {
                max = Math.max(max, Math.abs(a[i][j] - b[i][j]));
            }
        }
        return max;
    }

    /** Ortalama kare hata (MSE). */
    public static double meanSquaredError(double[][] a, double[][] b) {
        double sum = 0;
        int count = 0;
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < a[i].length; j++) {
                double d = a[i][j] - b[i][j];
                sum += d * d;
                count++;
            }
        }
        return sum / count;
    }

    /** İlk k sütunu alır. */
    public static double[][] firstColumns(double[][] a, int k) {
        double[][] result = new double[a.length][k];
        for (int i = 0; i < a.length; i++) {
            System.arraycopy(a[i], 0, result[i], 0, k);
        }
        return result;
    }
}
