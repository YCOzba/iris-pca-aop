package com.irispca.pipeline;

import com.irispca.analysis.SeparabilityResult;
import com.irispca.analysis.VerificationResult;
import com.irispca.data.DatasetSummary;
import com.irispca.data.IrisDataset;
import com.irispca.data.PreparedData;
import com.irispca.pca.PcaModel;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Analiz akışının ürettiği tüm çıktılar.
 *
 * @param separability ilk iki bileşen yoksa null
 */
public record PipelineResult(IrisDataset dataset, DatasetSummary summary, PreparedData data, PcaModel pca,
                             double[][] z, VerificationResult verification,
                             Map<String, Integer> varianceThresholds, Map<Integer, Double> reconstruction,
                             SeparabilityResult separability, List<Path> figures) {

    @Override
    public String toString() {
        return "PipelineResult(" + dataset.size() + " örnek, " + pca.getNComponents() + " bileşen, "
                + figures.size() + " grafik)";
    }
}
