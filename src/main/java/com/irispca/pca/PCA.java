package com.irispca.pca;

import com.irispca.exception.PcaException;
import com.irispca.math.EigenDecomposition;
import com.irispca.math.Matrices;

/**
 * Sıfırdan yazılmış Temel Bileşenler Analizi (PCA).
 *
 * <pre>
 * 1. Merkezleme          : Xc = X - μ
 * 2. Kovaryans matrisi   : C = (Xcᵀ · Xc) / (n - 1)
 * 3. Özdeğer ayrışımı    : C·v = λ·v      (C simetrik → Jacobi yöntemi)
 * 4. Sıralama            : özdeğerler büyükten küçüğe, özvektörler aynı sırada
 * 5. Seçim               : ilk k özvektör → temel bileşenler (W)
 * 6. İzdüşüm             : Z = Xc · Wᵀ
 *
 * Açıklanan varyans oranı = λ_i / Σλ
 * Yükler (loadings)       = v_i · √λ_i   (özellik ile bileşen arasındaki korelasyon)
 * </pre>
 *
 * Sonuçlar scikit-learn'ün PCA sınıfının değerleriyle karşılaştırılarak
 * doğrulanmıştır (bkz. PcaTest).
 */
public class PCA implements PcaModel {

    private final ComponentSelection selection;
    private double[] mean;
    private double[][] covariance;
    private double[][] components;
    private double[] explainedVariance;
    private double[] explainedVarianceRatio;
    private double[] allEigenvalues;
    private double[] singularValues;
    private int nComponents;
    private int nSamples;

    public PCA(ComponentSelection selection) {
        this.selection = selection == null ? ComponentSelection.all() : selection;
    }

    public PCA(int nComponents) {
        this(ComponentSelection.count(nComponents));
    }

    // ------------------------------------------------------------------ fit
    @Override
    public PcaModel fit(double[][] x) {
        int n = x.length;
        int d = x[0].length;

        mean = Matrices.columnMeans(x);
        double[][] centered = Matrices.subtractRow(x, mean);
        covariance = Matrices.covariance(centered);

        EigenDecomposition eigen = EigenDecomposition.ofSymmetric(covariance);
        double[] eigenvalues = eigen.values();
        double[][] eigenvectors = eigen.vectors();
        for (int i = 0; i < d; i++) {
            eigenvalues[i] = Math.max(eigenvalues[i], 0.0); // sayısal -0 değerleri
            fixSign(eigenvectors[i]);
        }

        double total = 0;
        for (double v : eigenvalues) {
            total += v;
        }
        if (total <= 0) {
            throw new PcaException("toplam varyans sıfır; veri sabit görünüyor");
        }
        double[] ratios = new double[d];
        for (int i = 0; i < d; i++) {
            ratios[i] = eigenvalues[i] / total;
        }

        int k = selection.resolve(ratios);
        nSamples = n;
        nComponents = k;
        allEigenvalues = eigenvalues;
        components = new double[k][];
        explainedVariance = new double[k];
        explainedVarianceRatio = new double[k];
        singularValues = new double[k];
        for (int i = 0; i < k; i++) {
            components[i] = eigenvectors[i];
            explainedVariance[i] = eigenvalues[i];
            explainedVarianceRatio[i] = ratios[i];
            singularValues[i] = Math.sqrt(eigenvalues[i] * (n - 1));
        }
        return this;
    }

    /**
     * İşaret belirsizliği: v ve -v aynı bileşendir. Tekrarlanabilir sonuç için
     * mutlak değeri en büyük eleman pozitif yapılır.
     */
    private static void fixSign(double[] vector) {
        int maxIndex = 0;
        for (int i = 1; i < vector.length; i++) {
            if (Math.abs(vector[i]) > Math.abs(vector[maxIndex])) {
                maxIndex = i;
            }
        }
        if (vector[maxIndex] < 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] = -vector[i];
            }
        }
    }

    // ------------------------------------------------------------ dönüşüm
    @Override
    public double[][] transform(double[][] x) {
        return Matrices.multiply(Matrices.subtractRow(x, mean), Matrices.transpose(components));
    }

    @Override
    public double[][] fitTransform(double[][] x) {
        fit(x);
        return transform(x);
    }

    @Override
    public double[][] inverseTransform(double[][] z) {
        return Matrices.addRow(Matrices.multiply(z, components), mean);
    }

    // ------------------------------------------------------------ analiz
    @Override
    public double reconstructionError(double[][] x) {
        return Matrices.meanSquaredError(x, inverseTransform(transform(x)));
    }

    @Override
    public double[][] loadings() {
        int d = components[0].length;
        double[][] loadings = new double[d][nComponents];
        for (int f = 0; f < d; f++) {
            for (int c = 0; c < nComponents; c++) {
                loadings[f][c] = components[c][f] * Math.sqrt(explainedVariance[c]);
            }
        }
        return loadings;
    }

    @Override
    public double[] cumulativeVarianceRatio() {
        double total = 0;
        for (double v : allEigenvalues) {
            total += v;
        }
        double[] cumulative = new double[allEigenvalues.length];
        double running = 0;
        for (int i = 0; i < allEigenvalues.length; i++) {
            running += allEigenvalues[i];
            cumulative[i] = running / total;
        }
        return cumulative;
    }

    // ------------------------------------------------------------ getter'lar
    @Override
    public ComponentSelection getSelection() {
        return selection;
    }

    @Override
    public boolean isFitted() {
        return components != null;
    }

    @Override
    public int getNComponents() {
        return nComponents;
    }

    @Override
    public int getNFeatures() {
        return mean == null ? 0 : mean.length;
    }

    @Override
    public int getNSamples() {
        return nSamples;
    }

    @Override
    public double[] getMean() {
        return mean.clone();
    }

    @Override
    public double[][] getCovariance() {
        return Matrices.copy(covariance);
    }

    @Override
    public double[][] getComponents() {
        return Matrices.copy(components);
    }

    @Override
    public double[] getExplainedVariance() {
        return explainedVariance.clone();
    }

    @Override
    public double[] getExplainedVarianceRatio() {
        return explainedVarianceRatio.clone();
    }

    @Override
    public double[] getAllEigenvalues() {
        return allEigenvalues.clone();
    }

    @Override
    public double[] getSingularValues() {
        return singularValues.clone();
    }

    @Override
    public String toString() {
        return "PCA(n_components=" + selection + (isFitted() ? ", k=" + nComponents : "") + ")";
    }
}
