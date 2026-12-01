package com.irispca.data;

import java.util.List;

/**
 * Ön işleme sonucunda PCA'ya hazır veri.
 *
 * @param x            standartlaştırılmış özellik matrisi (n × 4)
 * @param xRaw         ölçeklenmemiş özellik matrisi (cm)
 * @param y            sınıf etiketleri (0 = setosa, 1 = versicolor, 2 = virginica)
 * @param featureNames özellik adları
 * @param targetNames  sınıf adları
 * @param means        her özelliğin ortalaması
 * @param stds         her özelliğin standart sapması
 * @param report       ön işleme özeti
 */
public record PreparedData(double[][] x, double[][] xRaw, int[] y, List<String> featureNames,
                           List<String> targetNames, double[] means, double[] stds,
                           PreprocessingReport report) {

    /** Ön işleme adımlarının özeti. */
    public record PreprocessingReport(int rowsBefore, int rowsAfter, int missingFilled,
                                      int duplicatesDropped, String scaling) {
    }

    @Override
    public String toString() {
        return "PreparedData(" + x.length + "x" + (x.length == 0 ? 0 : x[0].length) + ")";
    }
}
