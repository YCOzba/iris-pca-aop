package com.irispca.data;

import java.util.List;
import java.util.Map;

/**
 * Veri setinin neleri kapsadığını özetleyen rapor.
 *
 * @param nSamples          örnek (satır) sayısı
 * @param nFeatures         özellik sayısı
 * @param classDistribution türlere göre örnek sayısı
 * @param missingValues     sütunlara göre eksik değer sayısı
 * @param duplicateRows     tekrarlı satır sayısı
 * @param statistics        özellik başına tanımlayıcı istatistikler
 * @param classMeans        türlere göre özellik ortalamaları
 * @param correlation       özellikler arası Pearson korelasyon matrisi
 */
public record DatasetSummary(int nSamples, int nFeatures, Map<String, Integer> classDistribution,
                             Map<String, Integer> missingValues, int duplicateRows,
                             List<FeatureStats> statistics, Map<String, double[]> classMeans,
                             double[][] correlation) {

    public int totalMissing() {
        return missingValues.values().stream().mapToInt(Integer::intValue).sum();
    }
}
