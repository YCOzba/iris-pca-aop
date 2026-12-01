package com.irispca.math;

/**
 * Simetrik bir matrisin özdeğer ayrışımı: C·v = λ·v.
 *
 * @param values  özdeğerler, büyükten küçüğe sıralı
 * @param vectors özvektörler; {@code vectors[i]}, {@code values[i]}'ye karşılık gelen birim vektördür
 */
public record EigenDecomposition(double[] values, double[][] vectors) {

    /**
     * Jacobi dönüşüm yöntemiyle simetrik matrisin özdeğer/özvektörlerini hesaplar.
     *
     * <p>Her adımda köşegen dışındaki en büyük eleman bir düzlem dönüşüyle
     * (Givens rotasyonu) sıfırlanır. Matris köşegenleşince köşegen = özdeğerler,
     * birikmiş dönüşüm matrisinin sütunları = özvektörler olur. Simetrik
     * matrisler için kararlı ve çok hassas (~1e-15) bir yöntemdir; NumPy'nin
     * {@code eigh} fonksiyonuyla aynı sonucu verir.</p>
     */
    public static EigenDecomposition ofSymmetric(double[][] matrix) {
        int n = matrix.length;
        double[][] a = Matrices.copy(matrix);
        double[][] v = Matrices.identity(n);

        for (int sweep = 0; sweep < 100; sweep++) {
            double offDiagonal = 0;
            for (int p = 0; p < n; p++) {
                for (int q = p + 1; q < n; q++) {
                    offDiagonal += a[p][q] * a[p][q];
                }
            }
            if (offDiagonal < 1e-30) {
                break; // yakınsadı
            }
            for (int p = 0; p < n; p++) {
                for (int q = p + 1; q < n; q++) {
                    if (Math.abs(a[p][q]) < 1e-300) {
                        continue;
                    }
                    rotate(a, v, p, q);
                }
            }
        }

        double[] values = new double[n];
        for (int i = 0; i < n; i++) {
            values[i] = a[i][i];
        }
        // Büyükten küçüğe sırala; özvektörleri (v'nin sütunları) aynı sırada satır olarak al.
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, (i, j) -> Double.compare(values[j], values[i]));
        double[] sortedValues = new double[n];
        double[][] sortedVectors = new double[n][n];
        for (int k = 0; k < n; k++) {
            sortedValues[k] = values[order[k]];
            for (int i = 0; i < n; i++) {
                sortedVectors[k][i] = v[i][order[k]];
            }
        }
        return new EigenDecomposition(sortedValues, sortedVectors);
    }

    /** a[p][q] elemanını sıfırlayan Jacobi rotasyonu. */
    private static void rotate(double[][] a, double[][] v, int p, int q) {
        int n = a.length;
        double theta = (a[q][q] - a[p][p]) / (2 * a[p][q]);
        double t = Math.signum(theta) / (Math.abs(theta) + Math.sqrt(theta * theta + 1));
        if (theta == 0) {
            t = 1;
        }
        double c = 1 / Math.sqrt(t * t + 1);
        double s = t * c;
        for (int k = 0; k < n; k++) { // A ← A·J
            double akp = a[k][p];
            double akq = a[k][q];
            a[k][p] = c * akp - s * akq;
            a[k][q] = s * akp + c * akq;
        }
        for (int k = 0; k < n; k++) { // A ← Jᵀ·A
            double apk = a[p][k];
            double aqk = a[q][k];
            a[p][k] = c * apk - s * aqk;
            a[q][k] = s * apk + c * aqk;
        }
        for (int k = 0; k < n; k++) { // V ← V·J
            double vkp = v[k][p];
            double vkq = v[k][q];
            v[k][p] = c * vkp - s * vkq;
            v[k][q] = s * vkp + c * vkq;
        }
    }

    /**
     * Bağımsız ikinci yöntem: kuvvet yinelemesi (power iteration) + söndürme (deflation).
     * Jacobi sonuçlarını doğrulamak için kullanılır (bkz. PcaAnalyzer#verify).
     */
    public static EigenDecomposition byPowerIteration(double[][] matrix, int maxIterations, double tolerance) {
        int n = matrix.length;
        double[][] a = Matrices.copy(matrix);
        double[] values = new double[n];
        double[][] vectors = new double[n][];
        for (int k = 0; k < n; k++) {
            double[] x = new double[n];
            for (int i = 0; i < n; i++) {
                x[i] = 1.0 / Math.sqrt(n) + 0.01 * (i + 1); // sabit, rastgele olmayan başlangıç
            }
            normalize(x);
            double lambda = 0;
            for (int iter = 0; iter < maxIterations; iter++) {
                double[] next = Matrices.multiply(a, x);
                double newLambda = Matrices.dot(x, next);
                if (Matrices.dot(next, next) < 1e-300) {
                    break; // kalan matris sıfır
                }
                normalize(next);
                double change = 0;
                for (int i = 0; i < n; i++) {
                    change = Math.max(change, Math.abs(Math.abs(next[i]) - Math.abs(x[i])));
                }
                x = next;
                boolean converged = change < tolerance && Math.abs(newLambda - lambda) < tolerance;
                lambda = newLambda;
                if (converged) {
                    break;
                }
            }
            values[k] = Matrices.dot(x, Matrices.multiply(a, x));
            vectors[k] = x;
            for (int i = 0; i < n; i++) { // söndürme: A ← A - λ·x·xᵀ
                for (int j = 0; j < n; j++) {
                    a[i][j] -= values[k] * x[i] * x[j];
                }
            }
        }
        return new EigenDecomposition(values, vectors);
    }

    private static void normalize(double[] x) {
        double norm = Math.sqrt(Matrices.dot(x, x));
        for (int i = 0; i < x.length; i++) {
            x[i] /= norm;
        }
    }
}
