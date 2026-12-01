package com.irispca.analysis;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * Sınıf ayrımını ölçmek için kullanılan küçük makine öğrenmesi araçları:
 * k-en yakın komşu sınıflandırıcı, katmanlı k-katlı çapraz doğrulama ve
 * silhouette skoru. Tanımlar scikit-learn ile aynıdır.
 */
public final class MachineLearning {

    private MachineLearning() {
    }

    public static double euclidean(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            double d = a[i] - b[i];
            sum += d * d;
        }
        return Math.sqrt(sum);
    }

    /**
     * k-NN ile tek bir örneğin sınıfını tahmin eder: en yakın k eğitim
     * örneğinin çoğunluk oyu. Eşitlikte küçük etiket seçilir.
     */
    public static int knnPredict(double[][] trainX, int[] trainY, double[] sample, int k, int nClasses) {
        Integer[] order = IntStream.range(0, trainX.length).boxed().toArray(Integer[]::new);
        double[] distances = new double[trainX.length];
        for (int i = 0; i < trainX.length; i++) {
            distances[i] = euclidean(trainX[i], sample);
        }
        Arrays.sort(order, Comparator.comparingDouble(i -> distances[i]));
        int[] votes = new int[nClasses];
        for (int i = 0; i < Math.min(k, order.length); i++) {
            votes[trainY[order[i]]]++;
        }
        int best = 0;
        for (int c = 1; c < nClasses; c++) {
            if (votes[c] > votes[best]) {
                best = c;
            }
        }
        return best;
    }

    /**
     * Katmanlı (stratified) k-katlı bölme: her katta sınıf oranları korunur.
     * scikit-learn'ün {@code StratifiedKFold(shuffle=False)} algoritmasıyla aynıdır.
     *
     * @return her örneğin ait olduğu test katının numarası
     */
    public static int[] stratifiedFolds(int[] y, int nSplits) {
        int nClasses = Arrays.stream(y).max().orElse(0) + 1;
        int[] sorted = y.clone();
        Arrays.sort(sorted);
        int[][] allocation = new int[nSplits][nClasses];
        for (int i = 0; i < sorted.length; i++) {
            allocation[i % nSplits][sorted[i]]++;
        }
        int[] folds = new int[y.length];
        for (int c = 0; c < nClasses; c++) {
            int fold = 0;
            int usedInFold = 0;
            for (int i = 0; i < y.length; i++) {
                if (y[i] != c) {
                    continue;
                }
                while (usedInFold >= allocation[fold][c]) {
                    fold++;
                    usedInFold = 0;
                }
                folds[i] = fold;
                usedInFold++;
            }
        }
        return folds;
    }

    /** k-NN sınıflandırıcının katmanlı çapraz doğrulama ile ortalama doğruluğu. */
    public static double crossValidatedKnnAccuracy(double[][] x, int[] y, int k, int nSplits) {
        int nClasses = Arrays.stream(y).max().orElse(0) + 1;
        int[] folds = stratifiedFolds(y, nSplits);
        double accuracySum = 0;
        for (int fold = 0; fold < nSplits; fold++) {
            final int f = fold;
            int[] trainIdx = IntStream.range(0, y.length).filter(i -> folds[i] != f).toArray();
            int[] testIdx = IntStream.range(0, y.length).filter(i -> folds[i] == f).toArray();
            double[][] trainX = Arrays.stream(trainIdx).mapToObj(i -> x[i]).toArray(double[][]::new);
            int[] trainY = Arrays.stream(trainIdx).map(i -> y[i]).toArray();
            int correct = 0;
            for (int i : testIdx) {
                if (knnPredict(trainX, trainY, x[i], k, nClasses) == y[i]) {
                    correct++;
                }
            }
            accuracySum += (double) correct / testIdx.length;
        }
        return accuracySum / nSplits;
    }

    /**
     * Ortalama silhouette skoru: s = (b - a) / max(a, b).
     * a = kendi kümesine ortalama uzaklık, b = en yakın diğer kümeye ortalama uzaklık.
     * 1'e yakın = iyi ayrışmış kümeler, 0 civarı = iç içe geçmiş kümeler.
     */
    public static double silhouette(double[][] x, int[] labels) {
        int n = x.length;
        int nClusters = Arrays.stream(labels).max().orElse(0) + 1;
        int[] sizes = new int[nClusters];
        for (int label : labels) {
            sizes[label]++;
        }
        double total = 0;
        for (int i = 0; i < n; i++) {
            double[] sums = new double[nClusters];
            for (int j = 0; j < n; j++) {
                if (i != j) {
                    sums[labels[j]] += euclidean(x[i], x[j]);
                }
            }
            int own = labels[i];
            if (sizes[own] <= 1) {
                continue; // tek elemanlı kümede s = 0
            }
            double a = sums[own] / (sizes[own] - 1);
            double b = Double.POSITIVE_INFINITY;
            for (int c = 0; c < nClusters; c++) {
                if (c != own && sizes[c] > 0) {
                    b = Math.min(b, sums[c] / sizes[c]);
                }
            }
            total += (b - a) / Math.max(a, b);
        }
        return total / n;
    }
}
