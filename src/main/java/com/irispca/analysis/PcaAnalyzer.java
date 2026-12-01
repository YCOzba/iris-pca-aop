package com.irispca.analysis;

import com.irispca.math.EigenDecomposition;
import com.irispca.math.Matrices;
import com.irispca.pca.ComponentSelection;
import com.irispca.pca.PcaModel;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * PCA sonuçlarını doğrulayan ve ek analizler yapan sınıf.
 *
 * <p>Yeni PCA nesneleri bir fabrika fonksiyonu (Factory) ile üretilir. Bu
 * sayede AOP yapılandırması, analizörün oluşturduğu PCA'ların da örülmüş
 * (loglanan, ölçülen) olmasını sağlayabilir; sınıfın kendisi bunu bilmez
 * (Dependency Injection).</p>
 */
public class PcaAnalyzer implements Analyzer {

    private static final double TOLERANCE = 1e-8;
    private static final int KNN_NEIGHBORS = 5;
    private static final int CV_FOLDS = 5;

    private final Function<ComponentSelection, PcaModel> pcaFactory;

    public PcaAnalyzer(Function<ComponentSelection, PcaModel> pcaFactory) {
        this.pcaFactory = pcaFactory;
    }

    @Override
    public VerificationResult verify(double[][] x, PcaModel pca) {
        double[][] covariance = pca.getCovariance();
        double[][] components = pca.getComponents();
        double[] eigenvalues = pca.getAllEigenvalues();
        int k = components.length;

        // 1) C·v = λ·v
        double residual = 0;
        for (int i = 0; i < k; i++) {
            double[] cv = Matrices.multiply(covariance, components[i]);
            for (int j = 0; j < cv.length; j++) {
                residual = Math.max(residual, Math.abs(cv[j] - eigenvalues[i] * components[i][j]));
            }
        }
        // 2) W·Wᵀ = I
        double orthonormality = Matrices.maxAbsDifference(
                Matrices.multiply(components, Matrices.transpose(components)), Matrices.identity(k));
        // 3) Σλ = iz(C)
        double trace = 0;
        double eigenSum = 0;
        for (int i = 0; i < covariance.length; i++) {
            trace += covariance[i][i];
            eigenSum += eigenvalues[i];
        }
        // 4) Bağımsız yöntem: kuvvet yinelemesi
        EigenDecomposition power = EigenDecomposition.byPowerIteration(covariance, 10_000, 1e-15);
        double valueDiff = 0;
        double vectorDiff = 0;
        for (int i = 0; i < k; i++) {
            valueDiff = Math.max(valueDiff, Math.abs(power.values()[i] - eigenvalues[i]));
            double cosine = Math.abs(Matrices.dot(power.vectors()[i], components[i]));
            vectorDiff = Math.max(vectorDiff, Math.abs(1 - cosine));
        }
        // 5) Tüm bileşenlerle kayıpsız geri dönüş
        double reconstruction = pcaFactory.apply(ComponentSelection.all()).fit(x).reconstructionError(x);

        double traceDiff = Math.abs(trace - eigenSum);
        boolean match = residual < TOLERANCE && orthonormality < TOLERANCE && traceDiff < TOLERANCE
                && valueDiff < TOLERANCE && vectorDiff < TOLERANCE && reconstruction < TOLERANCE;
        return new VerificationResult(TOLERANCE, residual, orthonormality, traceDiff, valueDiff, vectorDiff,
                reconstruction, match);
    }

    @Override
    public Map<Integer, Double> reconstructionErrors(double[][] x) {
        Map<Integer, Double> errors = new LinkedHashMap<>();
        for (int k = 1; k <= x[0].length; k++) {
            errors.put(k, pcaFactory.apply(ComponentSelection.count(k)).fit(x).reconstructionError(x));
        }
        return errors;
    }

    @Override
    public Map<String, Integer> componentsForVariance(PcaModel pca) {
        double[] cumulative = pca.cumulativeVarianceRatio();
        Map<String, Integer> result = new LinkedHashMap<>();
        for (double threshold : new double[]{0.80, 0.90, 0.95, 0.99}) {
            int needed = cumulative.length;
            for (int i = 0; i < cumulative.length; i++) {
                if (cumulative[i] >= threshold) {
                    needed = i + 1;
                    break;
                }
            }
            result.put("%" + Math.round(threshold * 100), needed);
        }
        return result;
    }

    @Override
    public SeparabilityResult classSeparability(double[][] x, double[][] z, int[] y) {
        double[][] z2 = Matrices.firstColumns(z, 2);
        return new SeparabilityResult(
                MachineLearning.crossValidatedKnnAccuracy(x, y, KNN_NEIGHBORS, CV_FOLDS),
                MachineLearning.crossValidatedKnnAccuracy(z2, y, KNN_NEIGHBORS, CV_FOLDS),
                MachineLearning.silhouette(x, y),
                MachineLearning.silhouette(z2, y));
    }

    @Override
    public String toString() {
        return "PcaAnalyzer";
    }
}
