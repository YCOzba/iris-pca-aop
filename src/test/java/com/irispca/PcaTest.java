package com.irispca;

import com.irispca.analysis.MachineLearning;
import com.irispca.analysis.PcaAnalyzer;
import com.irispca.analysis.SeparabilityResult;
import com.irispca.analysis.VerificationResult;
import com.irispca.data.IrisDataLoader;
import com.irispca.data.PreparedData;
import com.irispca.math.EigenDecomposition;
import com.irispca.math.Matrices;
import com.irispca.pca.ComponentSelection;
import com.irispca.pca.PCA;
import com.irispca.testing.Test;

import java.util.Map;
import java.util.Random;

import static com.irispca.testing.Assert.assertArrayEquals;
import static com.irispca.testing.Assert.assertEquals;
import static com.irispca.testing.Assert.assertTrue;

/**
 * PCA implementasyonunun doğruluk testleri.
 *
 * <p>Referans değerler, aynı standartlaştırılmış Iris verisi üzerinde
 * scikit-learn 1.x {@code PCA} sınıfı çalıştırılarak elde edilmiştir.</p>
 */
public class PcaTest {

    private static final double[] SKLEARN_EIGENVALUES = {2.938085, 0.920165, 0.147742, 0.020854};
    private static final double[] SKLEARN_RATIOS = {0.729624, 0.228508, 0.036689, 0.005179};
    private static final double[][] SKLEARN_COMPONENTS = {
            {0.521066, -0.269347, 0.580413, 0.564857},
            {0.377418, 0.923296, 0.024492, 0.066942},
            {0.719566, -0.244382, -0.142126, -0.634273},
            {-0.261286, 0.123510, 0.801449, -0.523597}};
    private static final double[] SKLEARN_FIRST_ROW = {
            -2.2647028088075887, 0.4800265965209887, 0.12770602230015185, -0.024168203855477646};

    private final PreparedData data;
    private final PCA pca;

    public PcaTest() {
        IrisDataLoader loader = new IrisDataLoader();
        data = loader.preprocess(loader.loadBuiltin());
        pca = new PCA(ComponentSelection.all());
        pca.fit(data.x());
    }

    @Test
    public void eigenvaluesMatchScikitLearn() {
        assertArrayEquals(SKLEARN_EIGENVALUES, pca.getAllEigenvalues(), 1e-6);
    }

    @Test
    public void explainedVarianceRatiosMatchScikitLearn() {
        assertArrayEquals(SKLEARN_RATIOS, pca.getExplainedVarianceRatio(), 1e-6);
        assertEquals(1.0, pca.cumulativeVarianceRatio()[3], 1e-12);
    }

    @Test
    public void componentsMatchScikitLearn() {
        double[][] components = pca.getComponents();
        for (int i = 0; i < 4; i++) {
            assertArrayEquals(SKLEARN_COMPONENTS[i], components[i], 1e-6);
        }
    }

    @Test
    public void projectionMatchesScikitLearn() {
        assertArrayEquals(SKLEARN_FIRST_ROW, pca.transform(data.x())[0], 1e-9);
    }

    @Test
    public void componentsAreOrthonormal() {
        double[][] w = pca.getComponents();
        double[][] product = Matrices.multiply(w, Matrices.transpose(w));
        assertEquals(0.0, Matrices.maxAbsDifference(product, Matrices.identity(4)), 1e-12);
    }

    @Test
    public void inverseTransformWithAllComponentsIsLossless() {
        double[][] restored = pca.inverseTransform(pca.transform(data.x()));
        assertEquals(0.0, Matrices.maxAbsDifference(restored, data.x()), 1e-12);
    }

    @Test
    public void reconstructionErrorDecreasesWithMoreComponents() {
        Map<Integer, Double> errors = new PcaAnalyzer(PCA::new).reconstructionErrors(data.x());
        assertEquals(0.270376, errors.get(1), 1e-6);
        assertEquals(0.041868, errors.get(2), 1e-6);
        assertEquals(0.005179, errors.get(3), 1e-6);
        assertEquals(0.0, errors.get(4), 1e-12);
    }

    @Test
    public void varianceRatioSelectsMinimalComponentCount() {
        assertEquals(2, new PCA(ComponentSelection.varianceRatio(0.95)).fit(data.x()).getNComponents());
        assertEquals(3, new PCA(ComponentSelection.varianceRatio(0.99)).fit(data.x()).getNComponents());
        assertEquals(1, new PCA(ComponentSelection.varianceRatio(0.5)).fit(data.x()).getNComponents());
    }

    @Test
    public void componentSelectionParsesCommandLineValues() {
        assertEquals(ComponentSelection.Mode.ALL, ComponentSelection.parse("all").getMode());
        assertEquals(2, ComponentSelection.parse("2").getCount());
        assertEquals(0.95, ComponentSelection.parse("0.95").getRatio(), 1e-12);
    }

    @Test
    public void jacobiAgreesWithPowerIterationOnRandomMatrix() {
        Random random = new Random(7);
        double[][] x = new double[50][6];
        for (double[] row : x) {
            for (int j = 0; j < row.length; j++) {
                row[j] = random.nextGaussian() * (j + 1);
            }
        }
        double[][] cov = Matrices.covariance(Matrices.subtractRow(x, Matrices.columnMeans(x)));
        EigenDecomposition jacobi = EigenDecomposition.ofSymmetric(cov);
        EigenDecomposition power = EigenDecomposition.byPowerIteration(cov, 100_000, 1e-15);
        assertArrayEquals(jacobi.values(), power.values(), 1e-8);
    }

    @Test
    public void verificationPasses() {
        VerificationResult result = new PcaAnalyzer(PCA::new).verify(data.x(), pca);
        assertTrue(result.match(), "matematiksel doğrulama başarılı olmalı: " + result);
    }

    @Test
    public void separabilityMatchesScikitLearn() {
        SeparabilityResult s = new PcaAnalyzer(PCA::new).classSeparability(data.x(), pca.transform(data.x()), data.y());
        assertEquals(0.96, s.knnAccuracy4Features(), 1e-12);
        assertEquals(0.9133333333333333, s.knnAccuracy2Components(), 1e-12);
        assertEquals(0.3811261580543804, s.silhouette4Features(), 1e-9);
        assertEquals(0.40138681396007686, s.silhouette2Components(), 1e-9);
    }

    @Test
    public void stratifiedFoldsKeepClassBalance() {
        int[] folds = MachineLearning.stratifiedFolds(data.y(), 5);
        int[][] counts = new int[5][3];
        for (int i = 0; i < folds.length; i++) {
            counts[folds[i]][data.y()[i]]++;
        }
        for (int[] fold : counts) {
            assertArrayEquals(new double[]{10, 10, 10}, new double[]{fold[0], fold[1], fold[2]}, 0);
        }
    }
}
